package com.eventtix.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "ticket_order_history")
public class TicketOrderHistory {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "order_id", nullable = false)
  private Long orderId;

  @Column(name = "quantity_before", nullable = false)
  private int quantityBefore;

  @Column(name = "quantity_after", nullable = false)
  private int quantityAfter;

  @Column(name = "added_tickets", nullable = false)
  private int addedTickets;

  @Column(nullable = false)
  private int fee;

  @Column(name = "added_date", nullable = false)
  private LocalDate addedDate;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }

  public Long getOrderId() { return orderId; }
  public void setOrderId(Long orderId) { this.orderId = orderId; }

  public int getQuantityBefore() { return quantityBefore; }
  public void setQuantityBefore(int quantityBefore) { this.quantityBefore = quantityBefore; }

  public int getQuantityAfter() { return quantityAfter; }
  public void setQuantityAfter(int quantityAfter) { this.quantityAfter = quantityAfter; }

  public int getAddedTickets() { return addedTickets; }
  public void setAddedTickets(int addedTickets) { this.addedTickets = addedTickets; }

  public int getFee() { return fee; }
  public void setFee(int fee) { this.fee = fee; }

  public LocalDate getAddedDate() { return addedDate; }
  public void setAddedDate(LocalDate addedDate) { this.addedDate = addedDate; }
}
