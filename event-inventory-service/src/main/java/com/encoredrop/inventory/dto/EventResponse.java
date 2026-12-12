package com.encoredrop.inventory.dto;

import com.encoredrop.inventory.entity.Event;
import com.encoredrop.inventory.entity.EventStatus;

import java.time.Instant;
import java.util.UUID;

public record EventResponse(
        UUID id,
        UUID organizerId,
        String name,
        String venue,
        Instant eventTime,
        Instant dropTime,
        EventStatus status
) {
    public static EventResponse from(Event event) {
        return new EventResponse(event.getId(), event.getOrganizerId(), event.getName(), event.getVenue(),
                event.getEventTime(), event.getDropTime(), event.getStatus());
    }
}