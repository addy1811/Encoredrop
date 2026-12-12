package com.encoredrop.order.kafka;

import java.util.UUID;

// Component names are the JSON property names consumers read: must be holdId, not holdID.
// signature = HMAC(orderId|seatId|eventId|holdId) made with order-service's secret; inventory verifies it.
public record OrderConfirmedEvent(UUID orderId, UUID seatId, UUID eventId, UUID holdId, String signature) {
}
