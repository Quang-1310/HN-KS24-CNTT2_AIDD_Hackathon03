package com.fitslot.repository;

import com.fitslot.model.RescheduleHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RescheduleHistoryRepository extends JpaRepository<RescheduleHistory, Long> {
  List<RescheduleHistory> findByBooking_IdOrderByIdAsc(Long bookingId);
}
