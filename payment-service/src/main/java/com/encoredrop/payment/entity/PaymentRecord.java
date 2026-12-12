package com.encoredrop.payment.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** One Razorpay checkout attempt for one EncoreDrop order. */
@Entity
@Table(name = "payments")
public class PaymentRecord {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "razorpay_order_id", nullable = false, unique = true)
    private String razorpayOrderId;

    @Column(name = "razorpay_payment_id", unique = true)
    private String razorpayPaymentId;

    @Column(name = "amount_paise", nullable = false)
    private long amountPaise;

    @Column(nullable = false)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status = PaymentStatus.CREATED;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected PaymentRecord() {
    }

    public PaymentRecord(UUID orderId, UUID userId, String razorpayOrderId, long amountPaise, String currency) {
        this.orderId = orderId;
        this.userId = userId;
        this.razorpayOrderId = razorpayOrderId;
        this.amountPaise = amountPaise;
        this.currency = currency;
    }

    public UUID getId() { return id; }
    public UUID getOrderId() { return orderId; }
    public UUID getUserId() { return userId; }
    public String getRazorpayOrderId() { return razorpayOrderId; }
    public String getRazorpayPaymentId() { return razorpayPaymentId; }
    public long getAmountPaise() { return amountPaise; }
    public String getCurrency() { return currency; }
    public PaymentStatus getStatus() { return status; }

    public void markCaptured(String paymentId) { move(PaymentStatus.CAPTURED, paymentId); }
    public void markSettled() { move(PaymentStatus.SETTLED, razorpayPaymentId); }
    public void markRefunded(String paymentId) { move(PaymentStatus.REFUNDED, paymentId); }
    public void markRefundFailed(String paymentId) { move(PaymentStatus.REFUND_FAILED, paymentId); }

    private void move(PaymentStatus next, String paymentId) {
        this.status = next;
        this.razorpayPaymentId = paymentId;
        this.updatedAt = Instant.now();
    }
}
