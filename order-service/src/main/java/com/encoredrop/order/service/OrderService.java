package com.encoredrop.order.service;

import com.encoredrop.order.client.InventoryClient;
import com.encoredrop.order.client.InventoryClient.HoldCheck;
import com.encoredrop.order.dto.CreateOrderRequest;
import com.encoredrop.order.dto.InternalOrderResponse;
import com.encoredrop.order.dto.OrderResponse;
import com.encoredrop.order.entity.Order;
import com.encoredrop.order.entity.OrderStatus;
import com.encoredrop.order.entity.ProcessedEvent;
import com.encoredrop.order.exception.OrderNotFoundException;
import com.encoredrop.order.kafka.KafkaTopics;
import com.encoredrop.order.kafka.OrderConfirmedEvent;
import com.encoredrop.order.kafka.PaymentCompletedEvent;
import com.encoredrop.order.kafka.SeatReleaseRequestedEvent;
import com.encoredrop.order.outbox.OutboxService;
import com.encoredrop.order.repository.OrderRepository;
import com.encoredrop.order.repository.ProcessedEventRepository;
import com.encoredrop.order.security.EventSigner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Saga orchestrator. Never trusts the client (user and price come from the token and inventory) and
 * never trusts Kafka (payment events must carry payment-service's signature).
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final OutboxService outbox;
    private final ProcessedEventRepository processedEvents;
    private final EventSigner paymentEventSigner;
    private final EventSigner orderEventSigner;
    private final InventoryClient inventory;
    private final long expirySeconds;

    public OrderService(OrderRepository orderRepository, OutboxService outbox,
                        ProcessedEventRepository processedEvents,
                        @Qualifier("paymentEventSigner") EventSigner paymentEventSigner,
                        @Qualifier("orderEventSigner") EventSigner orderEventSigner,
                        InventoryClient inventory,
                        @Value("${order.expiry-seconds:360}") long expirySeconds) {
        this.orderRepository = orderRepository;
        this.outbox = outbox;
        this.processedEvents = processedEvents;
        this.paymentEventSigner = paymentEventSigner;
        this.orderEventSigner = orderEventSigner;
        this.inventory = inventory;
        this.expirySeconds = expirySeconds;
    }

    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request, UUID userId) {
        var existing = orderRepository.findByIdempotencyKey(request.idempotencyKey());
        if (existing.isPresent()) {
            if (!existing.get().getUserId().equals(userId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Idempotency key already used.");
            }
            return OrderResponse.from(existing.get());
        }

        // The hold must be real, unexpired, for this event, and taken by THIS user.
        HoldCheck hold = inventory.check(request.seatId(), request.holdId(), request.eventId());
        if (!hold.valid() || !userId.equals(hold.buyerUserId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Your reservation for this seat is missing or has expired.");
        }

        Order order = new Order(request.idempotencyKey(), userId, request.eventId(), request.seatId(),
                request.holdId(), hold.priceCents());   // price comes from inventory, never from the client
        order.markAwaitingPayment();
        order = orderRepository.save(order);

        log.info("Order {} created, awaiting payment", order.getId());
        return OrderResponse.from(order);
    }

    /** Owner or admin; everyone else sees "not found" so order ids cannot be probed. */
    @Transactional(readOnly = true)
    public OrderResponse getOrder(UUID orderId, UUID callerId, boolean admin) {
        return orderRepository.findById(orderId)
                .filter(o -> admin || o.getUserId().equals(callerId))
                .map(OrderResponse::from)
                .orElseThrow(() -> new OrderNotFoundException("No order with id " + orderId));
    }

    @Transactional(readOnly = true)
    public InternalOrderResponse getInternal(UUID orderId) {
        return orderRepository.findById(orderId)
                .map(InternalOrderResponse::from)
                .orElseThrow(() -> new OrderNotFoundException("No order with id " + orderId));
    }

    /** Happy path. Anything forged, duplicated, mismatched or late is logged and dropped, never confirmed. */
    @Transactional
    public void handlePaymentCompleted(PaymentCompletedEvent event) {
        if (event == null || event.eventId() == null || event.orderId() == null || event.paymentId() == null) {
            log.error("Rejected malformed PaymentCompleted: {}", event);
            return;
        }
        if (!paymentEventSigner.verify(event.signature(),
                event.eventId(), event.orderId(), event.paymentId(), event.amountPaise())) {
            log.error("Rejected PaymentCompleted with invalid signature for order {}", event.orderId());
            return;
        }
        if (processedEvents.existsById(event.eventId())) {
            log.info("Duplicate PaymentCompleted {} ignored", event.eventId());
            return;
        }
        Order order = orderRepository.findById(event.orderId()).orElse(null);
        if (order == null) {
            log.error("PaymentCompleted for unknown order {}", event.orderId());
            return;
        }
        if (event.amountPaise() != order.getAmountCents()) {
            log.error("PaymentCompleted amount {} does not match order {} amount {}",
                    event.amountPaise(), order.getId(), order.getAmountCents());
            return;
        }
        processedEvents.save(new ProcessedEvent(event.eventId()));

        if (order.getStatus() != OrderStatus.AWAITING_PAYMENT) {
            // Expired or already handled. payment-service sees this order is not CONFIRMED and refunds it.
            log.warn("Payment arrived for order {} in status {}; not confirming", order.getId(), order.getStatus());
            return;
        }

        order.markConfirmed();
        orderRepository.save(order);

        String signature = orderEventSigner.sign(order.getId(), order.getSeatId(), order.getEventId(), order.getHoldId());
        outbox.add(KafkaTopics.ORDER_CONFIRMED, order.getId().toString(), "orderConfirmed",
                new OrderConfirmedEvent(order.getId(), order.getSeatId(), order.getEventId(), order.getHoldId(), signature));
        log.info("Order {} CONFIRMED", order.getId());
    }

    /** The only way a seat is released for non-payment: the order outlived its reservation window. */
    @Transactional
    public int expireStaleOrders() {
        List<Order> stale = orderRepository.findByStatusAndCreatedAtBefore(
                OrderStatus.AWAITING_PAYMENT, Instant.now().minusSeconds(expirySeconds));
        for (Order order : stale) {
            order.markPaymentFailed();
            order.markCompensated();
            outbox.add(KafkaTopics.SEAT_RELEASE_REQUESTED, order.getId().toString(), "seatReleaseRequested",
                    new SeatReleaseRequestedEvent(order.getId(), order.getSeatId(), order.getHoldId()));
            log.warn("Order {} expired unpaid; seat release requested", order.getId());
        }
        orderRepository.saveAll(stale);
        return stale.size();
    }
}
