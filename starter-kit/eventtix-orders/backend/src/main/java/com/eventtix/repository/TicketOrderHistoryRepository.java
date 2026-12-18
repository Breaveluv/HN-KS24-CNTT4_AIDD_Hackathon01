package com.eventtix.repository;

import com.eventtix.model.TicketOrderHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketOrderHistoryRepository extends JpaRepository<TicketOrderHistory, Long> {
  List<TicketOrderHistory> findByOrderIdOrderByIdAsc(Long orderId);
}
