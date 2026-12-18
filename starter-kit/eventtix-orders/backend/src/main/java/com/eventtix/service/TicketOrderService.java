package com.eventtix.service;

import com.eventtix.dto.AddTicketsRequest;
import com.eventtix.dto.CreateOrderRequest;
import com.eventtix.exception.ApiException;
import com.eventtix.model.Event;
import com.eventtix.model.OrderStatus;
import com.eventtix.model.TicketOrder;
import com.eventtix.model.TicketOrderHistory;
import com.eventtix.model.TicketType;
import com.eventtix.repository.EventRepository;
import com.eventtix.repository.TicketOrderHistoryRepository;
import com.eventtix.repository.TicketOrderRepository;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketOrderService {
  public static final int MAX_TICKETS_PER_ORDER = 6;
  public static final int MAX_ADDED_TICKETS = 6;
  public static final int MAX_ADD_COUNT = 2;
  public static final String DISCOUNT_CODE_TIX10 = "TIX10";
  public static final int MAX_TIX10_DISCOUNT = 150000;
  private static final DateTimeFormatter STRICT_DATE_FORMATTER =
      DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);
  private static final List<OrderStatus> HOLDING_STATUSES = List.of(OrderStatus.PENDING, OrderStatus.PAID);

  private final TicketOrderRepository orderRepository;
  private final EventRepository eventRepository;
  private final TicketOrderHistoryRepository historyRepository;
  private final String configuredToday;

  public TicketOrderService(
      TicketOrderRepository orderRepository,
      EventRepository eventRepository,
      TicketOrderHistoryRepository historyRepository,
      @Value("${eventtix.today:}") String configuredToday) {
    this.orderRepository = orderRepository;
    this.eventRepository = eventRepository;
    this.historyRepository = historyRepository;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    if (configuredToday == null || configuredToday.isBlank()) {
      return LocalDate.now();
    }
    return LocalDate.parse(configuredToday.trim());
  }

  private TicketType parseTicketType(String rawTicketType) {
    try {
      return TicketType.valueOf(rawTicketType);
    } catch (IllegalArgumentException | NullPointerException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "ticketType must be STANDARD or VIP");
    }
  }

  public List<Event> listEvents() {
    return eventRepository.findAllByOrderByIdAsc();
  }

  public Map<String, Object> listOrders(String statusFilter, String ticketTypeFilter, String rawPage, String rawSize) {
    int page = parseIntParam(rawPage, "page");
    int size = parseIntParam(rawSize, "size");
    if (page < 1) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "page must be >= 1");
    }
    if (size < 1 || size > 50) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "size must be between 1 and 50");
    }

    OrderStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = OrderStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }

    TicketType ticketType = null;
    if (ticketTypeFilter != null && !ticketTypeFilter.isEmpty()) {
      ticketType = parseTicketType(ticketTypeFilter);
    }

    List<TicketOrder> orders = orderRepository.findAllByOrderByIdAsc();
    if (status != null) {
      final OrderStatus targetStatus = status;
      orders = orders.stream().filter(o -> o.getStatus() == targetStatus).toList();
    }
    if (ticketType != null) {
      final TicketType targetType = ticketType;
      orders = orders.stream().filter(o -> o.getTicketType() == targetType).toList();
    }

    int totalItems = orders.size();
    int totalPages = totalItems == 0 ? 0 : (totalItems + size - 1) / size;
    List<TicketOrder> pageItems;
    if (totalItems == 0 || page > totalPages) {
      pageItems = List.of();
    } else {
      int fromIndex = (page - 1) * size;
      int toIndex = Math.min(fromIndex + size, totalItems);
      pageItems = orders.subList(fromIndex, toIndex);
    }

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("orders", pageItems);
    result.put("page", page);
    result.put("size", size);
    result.put("totalItems", totalItems);
    result.put("totalPages", totalPages);
    return result;
  }

  private int parseIntParam(String raw, String name) {
    if (raw == null || raw.isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, name + " must be an integer");
    }
    try {
      return Integer.parseInt(raw.trim());
    } catch (NumberFormatException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, name + " must be an integer");
    }
  }

  /** Tickets held by PENDING and PAID orders of one event and one ticket type. */
  private int countHeldTickets(Long eventId, TicketType ticketType) {
    return orderRepository.findByEventIdAndTicketTypeAndStatusIn(eventId, ticketType, HOLDING_STATUSES).stream()
        .mapToInt(TicketOrder::getQuantity)
        .sum();
  }

  public TicketOrder createOrder(CreateOrderRequest request) {
    if (request == null || request.getCustomerName() == null || request.getCustomerName().isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "customerName is required");
    }
    if (request.getEventId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "eventId is required");
    }
    TicketType ticketType = parseTicketType(request.getTicketType());
    Integer quantity = request.getQuantity();
    if (quantity == null || quantity < 1 || quantity > MAX_TICKETS_PER_ORDER) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "quantity must be a whole number from 1 to 6");
    }
    Event event = eventRepository.findById(request.getEventId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Event not found"));
    if (event.getEventDate().isBefore(getToday())) {
      throw new ApiException(HttpStatus.CONFLICT, "The event is already over");
    }
    if (countHeldTickets(event.getId(), ticketType) + quantity > event.capacityFor(ticketType)) {
      throw new ApiException(HttpStatus.CONFLICT, "Not enough " + ticketType + " seats left for this event");
    }

    TicketOrder order = new TicketOrder();
    order.setEvent(event);
    order.setCustomerName(request.getCustomerName().trim());
    order.setTicketType(ticketType);
    order.setQuantity(quantity);
    order.setTicketAmount(quantity * event.priceFor(ticketType));
    order.setStatus(OrderStatus.PENDING);
    return orderRepository.save(order);
  }

  private TicketOrder findOrderOrThrow(Long orderId) {
    return orderRepository.findById(orderId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
  }

  @Transactional
  public TicketOrder cancelOrder(Long orderId) {
    TicketOrder order = findOrderOrThrow(orderId);
    if (order.getStatus() == OrderStatus.CANCELLED) {
      throw new ApiException(HttpStatus.CONFLICT, "Order is already cancelled");
    }

    Event event = order.getEvent();
    LocalDate today = getToday();
    boolean rescheduled = event.isRescheduled();

    if (order.getStatus() == OrderStatus.PAID) {
      if (!rescheduled) {
        throw new ApiException(HttpStatus.CONFLICT, "Only PENDING orders can be cancelled");
      }
      if (event.getEventDate().isBefore(today)) {
        throw new ApiException(HttpStatus.CONFLICT, "Cannot cancel an order after the event has passed");
      }
      order.setRefundAmount(order.getFinalAmount());
      order.setStatus(OrderStatus.CANCELLED);
      return orderRepository.save(order);
    }

    // Status is PENDING
    if (rescheduled) {
      if (event.getEventDate().isBefore(today)) {
        throw new ApiException(HttpStatus.CONFLICT, "Cannot cancel an order after the event has passed");
      }
    } else {
      long daysBeforeEvent = ChronoUnit.DAYS.between(today, event.getEventDate());
      if (daysBeforeEvent < 3) {
        throw new ApiException(HttpStatus.CONFLICT, "Orders can only be cancelled at least 3 days before the event");
      }
    }

    order.setStatus(OrderStatus.CANCELLED);
    return orderRepository.save(order);
  }

  public Map<String, Object> getOrderHistory(Long orderId) {
    TicketOrder order = findOrderOrThrow(orderId);
    List<TicketOrderHistory> history = historyRepository.findByOrderIdOrderByIdAsc(order.getId());
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("orderId", order.getId());
    result.put("history", history);
    return result;
  }

  @Transactional
  public Map<String, Object> addTickets(Long orderId, AddTicketsRequest request) {
    if (request == null || request.getAddedTickets() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "addedTickets must be an integer from 1 to 6");
    }
    JsonNode node = request.getAddedTickets();
    if (!node.isIntegralNumber() || !node.canConvertToInt()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "addedTickets must be an integer from 1 to 6");
    }
    int addedTickets = node.intValue();
    if (addedTickets < 1 || addedTickets > MAX_ADDED_TICKETS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "addedTickets must be an integer from 1 to 6");
    }

    TicketOrder order = findOrderOrThrow(orderId);
    if (order.getStatus() != OrderStatus.PENDING) {
      throw new ApiException(HttpStatus.CONFLICT, "Only PENDING orders can add tickets");
    }

    Event event = order.getEvent();
    LocalDate today = getToday();
    if (!event.getEventDate().isAfter(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot add tickets on or after the event date");
    }

    if (order.getAddCount() >= MAX_ADD_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "Tickets can be added at most 2 times per order");
    }

    int heldTickets = countHeldTickets(event.getId(), order.getTicketType());
    if (heldTickets + addedTickets > event.capacityFor(order.getTicketType())) {
      throw new ApiException(HttpStatus.CONFLICT, "Not enough " + order.getTicketType() + " seats left for this event");
    }

    int unitPrice = event.priceFor(order.getTicketType());
    int fullPriceCount = Math.min(addedTickets, 2);
    int discountedCount = Math.max(0, addedTickets - 2);
    int discountedUnitPrice = (unitPrice * 85) / 100;
    int fee = fullPriceCount * unitPrice + discountedCount * discountedUnitPrice;

    int quantityBefore = order.getQuantity();
    int quantityAfter = quantityBefore + addedTickets;
    order.setQuantity(quantityAfter);
    order.setAddCount(order.getAddCount() + 1);
    order.setAddedFee(order.getAddedFee() + fee);
    TicketOrder savedOrder = orderRepository.save(order);

    TicketOrderHistory entry = new TicketOrderHistory();
    entry.setOrderId(savedOrder.getId());
    entry.setQuantityBefore(quantityBefore);
    entry.setQuantityAfter(quantityAfter);
    entry.setAddedTickets(addedTickets);
    entry.setFee(fee);
    entry.setAddedDate(today);
    historyRepository.save(entry);

    List<TicketOrderHistory> history = historyRepository.findByOrderIdOrderByIdAsc(savedOrder.getId());
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("order", savedOrder);
    result.put("fee", fee);
    result.put("history", history);
    return result;
  }

  @Transactional
  public Map<String, Object> payOrder(Long orderId, String discountCode) {
    TicketOrder order = findOrderOrThrow(orderId);
    if (order.getStatus() != OrderStatus.PENDING) {
      throw new ApiException(HttpStatus.CONFLICT, "Only PENDING orders can be paid");
    }

    LocalDate today = getToday();
    if (order.getEvent().getEventDate().isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot pay for an event that has already passed");
    }

    int subtotal = order.getTicketAmount() + order.getAddedFee();
    int discount = 0;
    String appliedCode = null;

    if (discountCode != null && !discountCode.isEmpty()) {
      if (!DISCOUNT_CODE_TIX10.equals(discountCode)) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid discount code");
      }
      if (order.getQuantity() < 2) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Discount code TIX10 requires at least 2 tickets");
      }
      discount = (int) Math.min(((long) subtotal * 10L) / 100L, MAX_TIX10_DISCOUNT);
      appliedCode = DISCOUNT_CODE_TIX10;
    }

    int finalAmount = subtotal - discount;
    order.setDiscountCode(appliedCode);
    order.setDiscount(discount);
    order.setFinalAmount(finalAmount);
    order.setStatus(OrderStatus.PAID);
    order.setPaidDate(today);
    TicketOrder savedOrder = orderRepository.save(order);

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("order", savedOrder);
    result.put("subtotal", subtotal);
    result.put("discount", discount);
    result.put("finalAmount", finalAmount);
    return result;
  }

  private LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || rawDate.isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is required (YYYY-MM-DD)");
    }
    try {
      return LocalDate.parse(rawDate.trim(), STRICT_DATE_FORMATTER);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid date in YYYY-MM-DD format");
    }
  }

  public Map<String, Object> getTicketSalesReport(String rawFrom, String rawTo) {
    LocalDate fromDate = parseStrictDate(rawFrom, "from");
    LocalDate toDate = parseStrictDate(rawTo, "to");
    if (fromDate.isAfter(toDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "from must be before or equal to to");
    }

    List<TicketOrder> paidOrdersList =
        orderRepository.findByStatusAndPaidDateBetween(OrderStatus.PAID, fromDate, toDate);
    int paidOrders = paidOrdersList.size();
    int discountedOrders = (int) paidOrdersList.stream().filter(o -> o.getDiscount() > 0).count();
    int discountRate = paidOrders == 0 ? 0 : (int) Math.round(discountedOrders * 100.0 / paidOrders);
    long revenue = paidOrdersList.stream().mapToLong(TicketOrder::getFinalAmount).sum();

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("from", fromDate.toString());
    result.put("to", toDate.toString());
    result.put("paidOrders", paidOrders);
    result.put("discountedOrders", discountedOrders);
    result.put("discountRate", discountRate);
    result.put("revenue", revenue);
    return result;
  }
}
