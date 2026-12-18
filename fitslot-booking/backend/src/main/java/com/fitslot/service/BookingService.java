package com.fitslot.service;

import com.fitslot.dto.CancelBookingRequest;
import com.fitslot.dto.CreateBookingRequest;
import com.fitslot.dto.MonthlyCategoryReport;
import com.fitslot.dto.MonthlyReportResponse;
import com.fitslot.dto.RescheduleBookingRequest;
import com.fitslot.dto.RescheduleBookingResponse;
import com.fitslot.exception.ApiException;
import com.fitslot.model.Booking;
import com.fitslot.model.BookingStatus;
import com.fitslot.model.CancelledBy;
import com.fitslot.model.ClassCategory;
import com.fitslot.model.RescheduleHistory;
import com.fitslot.model.Trainer;
import com.fitslot.repository.BookingRepository;
import com.fitslot.repository.RescheduleHistoryRepository;
import com.fitslot.repository.TrainerRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {
  public static final LocalTime OPENING_TIME = LocalTime.of(6, 0);
  public static final LocalTime CLOSING_TIME = LocalTime.of(22, 0);
  private static final List<BookingStatus> ACTIVE_STATUSES = List.of(BookingStatus.BOOKED, BookingStatus.CHECKED_IN);

  private static final int MAX_RESCHEDULE_COUNT = 2;
  private static final int MAX_RESCHEDULE_DAYS_AHEAD = 7;

  private final BookingRepository bookingRepository;
  private final TrainerRepository trainerRepository;
  private final RescheduleHistoryRepository rescheduleHistoryRepository;
  private final String configuredToday;

  public BookingService(
      BookingRepository bookingRepository,
      TrainerRepository trainerRepository,
      RescheduleHistoryRepository rescheduleHistoryRepository,
      @Value("${fitslot.today:2026-12-22}") String configuredToday) {
    this.bookingRepository = bookingRepository;
    this.trainerRepository = trainerRepository;
    this.rescheduleHistoryRepository = rescheduleHistoryRepository;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  /** HH:mm, minutes 00 or 30, the session starts at 06:00 or later and ends at 22:00 or earlier. */
  public LocalTime parseStartTime(String rawTime, String fieldName, int sessionMinutes) {
    if (rawTime == null || !rawTime.matches("^\\d{2}:\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid HH:mm time");
    }
    LocalTime time;
    try {
      time = LocalTime.parse(rawTime);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid time");
    }
    if (time.getMinute() != 0 && time.getMinute() != 30) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must start on the hour or half hour");
    }
    if (time.isBefore(OPENING_TIME) || time.isAfter(CLOSING_TIME.minusMinutes(sessionMinutes))) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "The session must start at 06:00 or later and end by 22:00");
    }
    return time;
  }

  /** Each session runs from its start (included) to its end (excluded): 08:00-09:00 and 09:00-10:00 do not overlap. */
  public static boolean timesOverlap(LocalTime startA, LocalTime endA, LocalTime startB, LocalTime endB) {
    return startA.isBefore(endB) && startB.isBefore(endA);
  }

  public List<Trainer> listTrainers() {
    return trainerRepository.findAllByOrderByIdAsc();
  }

  /** Sessions are listed by session date, then start time (earliest first), then id. */
  public List<Booking> listBookings(String statusFilter, String categoryFilter) {
    BookingStatus status = parseEnumFilter(statusFilter, BookingStatus.class, "Invalid status filter");
    ClassCategory category = parseEnumFilter(categoryFilter, ClassCategory.class, "Invalid category filter");

    List<Booking> bookings = bookingRepository.findAllByOrderBySessionDateAscStartTimeAscIdAsc();
    if (status != null || category != null) {
      bookings = bookings.stream()
          .filter(b -> status == null || b.getStatus() == status)
          .filter(b -> category == null || b.getTrainer().getCategory() == category)
          .toList();
    }
    return bookings;
  }

  private <E extends Enum<E>> E parseEnumFilter(String rawValue, Class<E> enumType, String errorMessage) {
    if (rawValue == null || rawValue.isEmpty()) {
      return null;
    }
    try {
      return Enum.valueOf(enumType, rawValue);
    } catch (IllegalArgumentException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, errorMessage);
    }
  }

  @Transactional
  public Booking checkInBooking(Long id) {
    Booking booking = bookingRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
    if (booking.getStatus() != BookingStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED sessions can be checked in");
    }
    if (!booking.getSessionDate().equals(getToday())) {
      throw new ApiException(HttpStatus.CONFLICT, "Can only check in on the session date");
    }
    booking.setStatus(BookingStatus.CHECKED_IN);
    return bookingRepository.save(booking);
  }

  /** Rounds percentage fee to nearest 1,000 VND (half-up from 500 VND). */
  public static int calculatePercentageFee(int basePrice, int percent) {
    return (int) (((long) basePrice * percent + 50_000L) / 100_000L * 1000L);
  }

  public static int calculateRescheduleFee(int price, LocalTime newStartTime) {
    int percent;
    if (newStartTime.isBefore(LocalTime.of(12, 0))) {
      percent = 10;
    } else if (newStartTime.isBefore(LocalTime.of(17, 0))) {
      percent = 20;
    } else {
      percent = 30;
    }
    return calculatePercentageFee(price, percent);
  }

  @Transactional
  public RescheduleBookingResponse rescheduleBooking(Long id, RescheduleBookingRequest request) {
    Booking booking = bookingRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
    if (booking.getStatus() != BookingStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED sessions can be rescheduled");
    }
    LocalDate today = getToday();
    if (!booking.getSessionDate().isAfter(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Must reschedule at least 1 day before the session date");
    }
    if (booking.getRescheduleCount() >= MAX_RESCHEDULE_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "A session can be rescheduled at most 2 times");
    }
    if (request == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Request body is required");
    }

    LocalDate newDate = parseStrictDate(request.getNewDate(), "newDate");
    if (!newDate.isAfter(today)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newDate must be after today");
    }
    if (newDate.isAfter(booking.getSessionDate().plusDays(MAX_RESCHEDULE_DAYS_AHEAD))) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newDate cannot be more than 7 days after the current session date");
    }

    Trainer trainer = booking.getTrainer();
    LocalTime newStartTime = parseStartTime(request.getNewStartTime(), "newStartTime", trainer.getSessionMinutes());
    if (newDate.equals(booking.getSessionDate()) && newStartTime.equals(booking.getStartTime())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "New date and time must differ from the current schedule");
    }
    if (trainerIsBusy(trainer, newDate, newStartTime, booking.getId())) {
      throw new ApiException(HttpStatus.CONFLICT, "The trainer already has a session at this time");
    }

    int fee = calculateRescheduleFee(booking.getPrice(), newStartTime);

    RescheduleHistory entry = new RescheduleHistory();
    entry.setBooking(booking);
    entry.setOldDate(booking.getSessionDate());
    entry.setOldStartTime(booking.getStartTime());
    entry.setNewDate(newDate);
    entry.setNewStartTime(newStartTime);
    entry.setFee(fee);
    entry.setRescheduledDate(today);
    rescheduleHistoryRepository.save(entry);

    booking.setSessionDate(newDate);
    booking.setStartTime(newStartTime);
    booking.setRescheduleCount(booking.getRescheduleCount() + 1);
    booking.setRescheduleFee(booking.getRescheduleFee() + fee);
    Booking saved = bookingRepository.save(booking);

    List<RescheduleHistory> history = rescheduleHistoryRepository.findByBooking_IdOrderByIdAsc(saved.getId());
    return new RescheduleBookingResponse(saved, fee, history);
  }

  public List<RescheduleHistory> getRescheduleHistory(Long id) {
    if (!bookingRepository.existsById(id)) {
      throw new ApiException(HttpStatus.NOT_FOUND, "Booking not found");
    }
    return rescheduleHistoryRepository.findByBooking_IdOrderByIdAsc(id);
  }

  @Transactional
  public Booking cancelBooking(Long id, CancelBookingRequest request) {
    Booking booking = bookingRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
    if (booking.getStatus() != BookingStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED sessions can be cancelled");
    }
    if (request == null || request.getCancelledBy() == null || request.getCancelledBy().isEmpty()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "cancelledBy is required (MEMBER or GYM)");
    }
    CancelledBy cancelledBy;
    try {
      cancelledBy = CancelledBy.valueOf(request.getCancelledBy());
    } catch (IllegalArgumentException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "cancelledBy must be MEMBER or GYM");
    }

    LocalDate today = getToday();
    int cancelFee;
    int refundAmount;
    if (cancelledBy == CancelledBy.GYM) {
      cancelFee = 0;
      refundAmount = booking.getPrice() + booking.getRescheduleFee();
    } else {
      long daysNotice = ChronoUnit.DAYS.between(today, booking.getSessionDate());
      int penaltyPercent = daysNotice >= 3 ? 0 : (daysNotice >= 1 ? 30 : 50);
      cancelFee = calculatePercentageFee(booking.getPrice(), penaltyPercent);
      refundAmount = booking.getPrice() - cancelFee;
    }

    return applyCancellation(booking, cancelledBy, cancelFee, refundAmount, today);
  }

  @Transactional
  public Booking markNoShow(Long id) {
    Booking booking = bookingRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
    if (booking.getStatus() != BookingStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED sessions can be marked as no-show");
    }
    LocalDate today = getToday();
    if (!booking.getSessionDate().isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Can only mark no-show for past sessions");
    }
    return applyCancellation(booking, CancelledBy.MEMBER, booking.getPrice(), 0, today);
  }

  private Booking applyCancellation(
      Booking booking, CancelledBy cancelledBy, int cancelFee, int refundAmount, LocalDate cancelledDate) {
    booking.setStatus(BookingStatus.CANCELLED);
    booking.setCancelledBy(cancelledBy);
    booking.setCancelFee(cancelFee);
    booking.setRefundAmount(refundAmount);
    booking.setCancelledDate(cancelledDate);
    return bookingRepository.save(booking);
  }

  public MonthlyReportResponse getMonthlyReport(String rawMonth) {
    if (rawMonth == null || !rawMonth.matches("^\\d{4}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month must be a valid YYYY-MM value");
    }
    YearMonth targetMonth;
    try {
      targetMonth = YearMonth.parse(rawMonth);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month is not a valid calendar month");
    }

    List<Booking> monthBookings = bookingRepository.findAll().stream()
        .filter(b -> YearMonth.from(b.getSessionDate()).equals(targetMonth))
        .toList();

    List<MonthlyCategoryReport> categories = new ArrayList<>();
    for (ClassCategory category : ClassCategory.values()) {
      long checkedInCount = 0;
      long cancelledCount = 0;
      long revenue = 0;
      for (Booking booking : monthBookings) {
        if (booking.getTrainer().getCategory() != category) {
          continue;
        }
        if (booking.getStatus() == BookingStatus.CHECKED_IN) {
          checkedInCount++;
          revenue += (long) booking.getPrice() + booking.getRescheduleFee() - booking.getRefundAmount();
        } else if (booking.getStatus() == BookingStatus.CANCELLED) {
          cancelledCount++;
          revenue += (long) booking.getPrice() + booking.getRescheduleFee() - booking.getRefundAmount();
        }
      }
      categories.add(new MonthlyCategoryReport(category, checkedInCount, cancelledCount, revenue));
    }

    return new MonthlyReportResponse(rawMonth, categories);
  }

  private boolean trainerIsBusy(Trainer trainer, LocalDate date, LocalTime start, Long excludedBookingId) {
    LocalTime end = start.plusMinutes(trainer.getSessionMinutes());
    return bookingRepository.findByTrainerIdAndSessionDateAndStatusIn(trainer.getId(), date, ACTIVE_STATUSES).stream()
        .filter(other -> excludedBookingId == null || !other.getId().equals(excludedBookingId))
        .anyMatch(other -> timesOverlap(start, end, other.getStartTime(), other.getEndTime()));
  }

  public Booking createBooking(CreateBookingRequest request) {
    if (request == null || request.getMemberName() == null || request.getMemberName().isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "memberName is required");
    }
    if (request.getTrainerId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "trainerId is required");
    }
    Trainer trainer = trainerRepository.findById(request.getTrainerId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Trainer not found"));
    LocalDate sessionDate = parseStrictDate(request.getSessionDate(), "sessionDate");
    if (sessionDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "sessionDate cannot be in the past");
    }
    LocalTime startTime = parseStartTime(request.getStartTime(), "startTime", trainer.getSessionMinutes());
    if (trainerIsBusy(trainer, sessionDate, startTime, null)) {
      throw new ApiException(HttpStatus.CONFLICT, "The trainer already has a session at this time");
    }

    Booking booking = new Booking();
    booking.setTrainer(trainer);
    booking.setMemberName(request.getMemberName().trim());
    booking.setSessionDate(sessionDate);
    booking.setStartTime(startTime);
    booking.setPrice(trainer.getSessionPrice());
    booking.setStatus(BookingStatus.BOOKED);
    return bookingRepository.save(booking);
  }
}
