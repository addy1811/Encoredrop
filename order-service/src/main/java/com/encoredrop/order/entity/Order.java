package com.encoredrop.order.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * One row per checkout attempt. idempotencyKey is the client-supplied value
 * that makes a retried/double-clicked checkout safe — see
 * docs/DATABASE_DESIGN.md section 1.3.
 */
@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "idempotency_key", nullable = false, unique = true)
    private String idempotencyKey;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "seat_id", nullable = false)
    private UUID seatId;

    // Ties back to event-inventory-service's SeatHoldResponse.holdId
    @Column(name = "hold_id", nullable = false)
    private UUID holdId;

    @Column(name = "amount_cents", nullable = false)
    private long amountCents;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status = OrderStatus.PENDING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Order() {
        // JPA
    }

    public Order(String idempotencyKey, UUID userId, UUID eventId, UUID seatId,
                 UUID holdId, long amountCents) {
        this.idempotencyKey = idempotencyKey;
        this.userId = userId;
        this.eventId = eventId;
        this.seatId = seatId;
        this.holdId = holdId;
        this.amountCents = amountCents;
    }

    public UUID getId() {
        return id;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getEventId() {
        return eventId;
    }

    public UUID getSeatId() {
        return seatId;
    }

    public UUID getHoldId() {
        return holdId;
    }

    public long getAmountCents() {
        return amountCents;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void markAwaitingPayment() {
        this.status = OrderStatus.AWAITING_PAYMENT;
        this.updatedAt = Instant.now();
    }

    public void markConfirmed() {
        this.status = OrderStatus.CONFIRMED;
        this.updatedAt = Instant.now();
    }

    public void markPaymentFailed() {
        this.status = OrderStatus.PAYMENT_FAILED;
        this.updatedAt = Instant.now();
    }

    public void markCompensated() {
        this.status = OrderStatus.COMPENSATED;
        this.updatedAt = Instant.now();
    }
}