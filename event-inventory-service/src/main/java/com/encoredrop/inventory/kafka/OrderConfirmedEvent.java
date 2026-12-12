package com.encoredrop.inventory.kafka;

import java.util.UUID;

/** signature = HMAC(orderId|seatId|eventId|holdId) made by order-service; see OrderResultConsumer. */
public record OrderConfirmedEvent(UUID orderId, UUID seatId, UUID eventId, UUID holdId, String signature) {
}
