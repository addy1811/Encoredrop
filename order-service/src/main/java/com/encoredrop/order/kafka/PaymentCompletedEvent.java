package com.encoredrop.order.kafka;

import java.util.UUID;

/** signature = HMAC(eventId|orderId|paymentId|amountPaise) made by payment-service. */
public record PaymentCompletedEvent(UUID eventId, UUID orderId, String paymentId, long amountPaise, String signature) {
}
