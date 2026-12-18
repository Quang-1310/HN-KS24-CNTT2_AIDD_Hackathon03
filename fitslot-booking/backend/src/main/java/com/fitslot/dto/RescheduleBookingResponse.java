package com.fitslot.dto;

import com.fitslot.model.Booking;
import com.fitslot.model.RescheduleHistory;
import java.util.List;

public class RescheduleBookingResponse {
  private final Booking booking;
  private final int fee;
  private final List<RescheduleHistory> history;

  public RescheduleBookingResponse(Booking booking, int fee, List<RescheduleHistory> history) {
    this.booking = booking;
    this.fee = fee;
    this.history = history;
  }

  public Booking getBooking() { return booking; }
  public int getFee() { return fee; }
  public List<RescheduleHistory> getHistory() { return history; }
}

