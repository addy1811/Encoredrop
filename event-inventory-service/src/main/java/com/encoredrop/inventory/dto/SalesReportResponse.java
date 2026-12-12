package com.encoredrop.inventory.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The organizer's sales log for one event.
 *
 * @param onlineRevenueCents revenue from seats bought through the app (pre-sold seats are not counted)
 * @param sales              every SOLD seat, newest first; buyerUserId is null for pre-sold seats
 */
public record SalesReportResponse(
        String eventName,
        int totalSeats,
        int soldSeats,
        int heldSeats,
        int availableSeats,
        long onlineRevenueCents,
        List<Sale> sales
) {
    public record Sale(String seatLabel, long priceCents, UUID buyerUserId, Instant soldAt) {
    }
}