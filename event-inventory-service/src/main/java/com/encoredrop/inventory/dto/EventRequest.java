package com.encoredrop.inventory.dto;

import java.time.Instant;

/**
 * @param soldPercent share of seats that start out already SOLD (0-90); null means none
 */
public record EventRequest(
        String name,
        String venue,
        Instant eventTime,
        Instant dropTime,
        Integer seatCount,
        Long priceCents,
        Integer soldPercent
) {
}