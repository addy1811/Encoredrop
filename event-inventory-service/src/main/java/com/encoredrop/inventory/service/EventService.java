package com.encoredrop.inventory.service;

import com.encoredrop.inventory.dto.EventRequest;
import com.encoredrop.inventory.entity.Event;
import com.encoredrop.inventory.entity.EventStatus;
import com.encoredrop.inventory.entity.Seat;
import com.encoredrop.inventory.exception.EventApiException;
import com.encoredrop.inventory.repository.EventRepository;
import com.encoredrop.inventory.repository.SeatRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
public class EventService {

    public static final int MAX_SEATS = 1000;
    public static final int MAX_SOLD_PERCENT = 90;
    private static final int MAX_TEXT = 255;

    private final EventRepository eventRepository;
    private final SeatRepository seatRepository;

    public EventService(EventRepository eventRepository, SeatRepository seatRepository) {
        this.eventRepository = eventRepository;
        this.seatRepository = seatRepository;
    }

    /**
     * Creates the event and all its seats in one transaction. A share of the seats (soldPercent) is
     * picked at random and starts out SOLD, so the seat map does not begin fully green.
     */
    @Transactional
    public Event create(UUID organizerId, EventRequest request) {
        validate(request);

        Event event = new Event(organizerId, request.name().trim(), request.venue().trim(),
                request.eventTime(), request.dropTime());
        event.setStatus(request.dropTime().isAfter(Instant.now()) ? EventStatus.SCHEDULED : EventStatus.LIVE);
        event = eventRepository.save(event);

        List<Seat> seats = new ArrayList<>(request.seatCount());
        for (String label : SeatLayout.labels(request.seatCount())) {
            seats.add(new Seat(event, label, request.priceCents()));
        }

        int soldPercent = request.soldPercent() == null ? 0 : request.soldPercent();
        int soldCount = request.seatCount() * soldPercent / 100;
        Collections.shuffle(seats);
        seats.subList(0, soldCount).forEach(seat -> seat.markSold());

        seatRepository.saveAll(seats);
        return event;
    }

    private void validate(EventRequest r) {
        if (r == null) {
            throw EventApiException.invalid("The request body is required.");
        }
        if (isBlankOrTooLong(r.name())) {
            throw EventApiException.invalid("Event name is required (up to 255 characters).");
        }
        if (isBlankOrTooLong(r.venue())) {
            throw EventApiException.invalid("Venue is required (up to 255 characters).");
        }
        if (r.eventTime() == null || r.dropTime() == null) {
            throw EventApiException.invalid("Event time and on-sale time are required.");
        }
        if (!r.eventTime().isAfter(Instant.now())) {
            throw EventApiException.invalid("The event must be in the future.");
        }
        if (r.dropTime().isAfter(r.eventTime())) {
            throw EventApiException.invalid("Tickets must go on sale before the event starts.");
        }
        if (r.seatCount() == null || r.seatCount() < 1 || r.seatCount() > MAX_SEATS) {
            throw EventApiException.invalid("Number of tickets must be between 1 and " + MAX_SEATS + ".");
        }
        if (r.priceCents() == null || r.priceCents() <= 0) {
            throw EventApiException.invalid("Price must be greater than zero.");
        }
        if (r.soldPercent() != null && (r.soldPercent() < 0 || r.soldPercent() > MAX_SOLD_PERCENT)) {
            throw EventApiException.invalid("Already-sold percentage must be between 0 and " + MAX_SOLD_PERCENT + ".");
        }
    }

    private boolean isBlankOrTooLong(String text) {
        return text == null || text.isBlank() || text.trim().length() > MAX_TEXT;
    }
}