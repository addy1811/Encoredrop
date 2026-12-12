package com.encoredrop.inventory.controller;

import com.encoredrop.inventory.dto.EventRequest;
import com.encoredrop.inventory.dto.EventResponse;
import com.encoredrop.inventory.dto.SalesReportResponse;
import com.encoredrop.inventory.dto.SeatHoldResponse;
import com.encoredrop.inventory.dto.SeatResponse;
import com.encoredrop.inventory.exception.SeatNotFoundException;
import com.encoredrop.inventory.repository.EventRepository;
import com.encoredrop.inventory.repository.SeatRepository;
import com.encoredrop.inventory.security.AccessTokenValidator;
import com.encoredrop.inventory.service.EventService;
import com.encoredrop.inventory.service.SalesService;
import com.encoredrop.inventory.service.SeatHoldService;
import io.jsonwebtoken.Claims;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Reached via the Gateway at /api/events/** and /api/seats/** (see
 * gateway's application.yml routes).
 */
@RestController
public class EventSeatController {

    private final EventRepository eventRepository;
    private final SeatRepository seatRepository;
    private final SeatHoldService seatHoldService;
    private final EventService eventService;
    private final AccessTokenValidator accessTokenValidator;
    private final SalesService salesService;

    public EventSeatController(EventRepository eventRepository,
                                SeatRepository seatRepository,
                                SeatHoldService seatHoldService,
                                EventService eventService,
                                AccessTokenValidator accessTokenValidator,
                                SalesService salesService) {
        this.eventRepository = eventRepository;
        this.seatRepository = seatRepository;
        this.seatHoldService = seatHoldService;
        this.eventService = eventService;
        this.accessTokenValidator = accessTokenValidator;
        this.salesService = salesService;
    }

    /** The event list the frontend's home page renders, soonest first. */
    @GetMapping("/api/events")
    public List<EventResponse> listEvents() {
        return eventRepository.findAll().stream()
                .sorted(Comparator.comparing(event -> event.getEventTime()))
                .map(EventResponse::from)
                .toList();
    }

    /**
     * Creates an event and its seats. Organizers and admins only: the caller must send the access
     * token from auth-service (Authorization: Bearer ...) and its role must allow it.
     */
    @PostMapping("/api/events")
    @ResponseStatus(HttpStatus.CREATED)
    public EventResponse createEvent(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody EventRequest request) {
        Claims claims = accessTokenValidator.requireOrganizer(authorization);
        return EventResponse.from(eventService.create(UUID.fromString(claims.getSubject()), request));
    }

    /**
     * Sales log for an event: counts, revenue and who bought which seat. Organizers see their own
     * events only; admins see every event.
     */
    @GetMapping("/api/events/{eventId}/sales")
    public SalesReportResponse sales(
            @PathVariable UUID eventId,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        Claims claims = accessTokenValidator.requireOrganizer(authorization);
        boolean admin = "ADMIN".equals(claims.get("role", String.class));
        return salesService.report(eventId, UUID.fromString(claims.getSubject()), admin);
    }

    /** The seat map the frontend renders — AVAILABLE/HELD/SOLD per seat. */
    @GetMapping("/api/events/{eventId}/seats")
    public List<SeatResponse> listSeats(@PathVariable UUID eventId) {
        if (!eventRepository.existsById(eventId)) {
            throw new SeatNotFoundException("No event with id " + eventId);
        }
        return seatRepository.findByEventId(eventId).stream()
                .map(SeatResponse::from)
                .toList();
    }

    /**
     * Requires a valid waiting-room admission token for this seat's event —
     * see docs/ARCHITECTURE.md section 3 for the full flow this fits into.
     * The frontend calls this right after WaitingRoomService reports
     * `admitted: true`, passing that response's admissionToken here.
     */
    @PostMapping("/api/seats/{seatId}/hold")
    @ResponseStatus(HttpStatus.CREATED)
    public SeatHoldResponse holdSeat(
            @PathVariable UUID seatId,
            @RequestHeader("X-Admission-Token") String admissionToken) {
        return seatHoldService.holdSeat(seatId, admissionToken);
    }
}