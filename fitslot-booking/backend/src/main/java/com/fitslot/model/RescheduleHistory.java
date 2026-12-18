package com.fitslot.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "reschedule_history")
public class RescheduleHistory {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "booking_id", nullable = false)
  private Booking booking;

  @Column(name = "old_date", nullable = false)
  private LocalDate oldDate;

  @JsonFormat(pattern = "HH:mm")
  @Column(name = "old_start_time", nullable = false)
  private LocalTime oldStartTime;

  @Column(name = "new_date", nullable = false)
  private LocalDate newDate;

  @JsonFormat(pattern = "HH:mm")
  @Column(name = "new_start_time", nullable = false)
  private LocalTime newStartTime;

  @Column(nullable = false)
  private int fee;

  @Column(name = "rescheduled_date", nullable = false)
  private LocalDate rescheduledDate;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }

  public Booking getBooking() { return booking; }
  public void setBooking(Booking booking) { this.booking = booking; }

  @Transient
  public Long getBookingId() {
    return booking != null ? booking.getId() : null;
  }

  public LocalDate getOldDate() { return oldDate; }
  public void setOldDate(LocalDate oldDate) { this.oldDate = oldDate; }

  public LocalTime getOldStartTime() { return oldStartTime; }
  public void setOldStartTime(LocalTime oldStartTime) { this.oldStartTime = oldStartTime; }

  public LocalDate getNewDate() { return newDate; }
  public void setNewDate(LocalDate newDate) { this.newDate = newDate; }

  public LocalTime getNewStartTime() { return newStartTime; }
  public void setNewStartTime(LocalTime newStartTime) { this.newStartTime = newStartTime; }

  public int getFee() { return fee; }
  public void setFee(int fee) { this.fee = fee; }

  public LocalDate getRescheduledDate() { return rescheduledDate; }
  public void setRescheduledDate(LocalDate rescheduledDate) { this.rescheduledDate = rescheduledDate; }
}
