package com.encoredrop.payment.kafka;

import java.util.UUID;

/** signature = HMAC(eventId|orderId|paymentId|amountPaise), checked by order-service. */
public record PaymentCompletedEvent(UUID eventId, UUID orderId, String paymentId, long amountPaise, String signature) {
}
