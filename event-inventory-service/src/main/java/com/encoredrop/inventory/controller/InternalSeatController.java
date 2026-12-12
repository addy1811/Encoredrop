package com.encoredrop.inventory.controller;

import com.encoredrop.inventory.entity.Seat;
import com.encoredrop.inventory.entity.SeatStatus;
import com.encoredrop.inventory.exception.EventApiException;
import com.encoredrop.inventory.exception.SeatNotFoundException;
import com.encoredrop.inventory.repository.SeatRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.UUID;

/**
 * Service-to-service only (never routed by the gateway). order-service and payment-service ask
 * "is this hold real, unexpired and for this event, and what is the seat's true price?".
 */
@RestController
public class InternalSeatController {

    public record HoldCheckResponse(UUID seatId, UUID eventId, long priceCents, SeatStatus status,
                                    UUID holdId, UUID buyerUserId, boolean valid) {
    }

    private final SeatRepository seatRepository;
    private final byte[] internalKey;

    public InternalSeatController(SeatRepository seatRepository,
                                  @Value("${security.internal-api-key}") String internalKey) {
        this.seatRepository = seatRepository;
        this.internalKey = internalKey.getBytes(StandardCharsets.UTF_8);
    }

    @GetMapping("/internal/seats/{seatId}/hold-check")
    public HoldCheckResponse holdCheck(@PathVariable UUID seatId,
                                       @RequestParam UUID holdId,
                                       @RequestParam UUID eventId,
                                       @RequestHeader(value = "X-Internal-Key", required = false) String suppliedKey) {
        if (suppliedKey == null || !MessageDigest.isEqual(internalKey, suppliedKey.getBytes(StandardCharsets.UTF_8))) {
            throw EventApiException.forbidden("Internal endpoint.");
        }
        Seat seat = seatRepository.findWithEventById(seatId)
                .orElseThrow(() -> new SeatNotFoundException("No seat with id " + seatId));

        boolean valid = seat.getStatus() == SeatStatus.HELD
                && holdId.equals(seat.getHeldByOrderId())
                && seat.getEvent().getId().equals(eventId)
                && seat.getHoldExpiresAt() != null
                && seat.getHoldExpiresAt().isAfter(Instant.now());

        return new HoldCheckResponse(seat.getId(), seat.getEvent().getId(), seat.getPriceCents(),
                seat.getStatus(), seat.getHeldByOrderId(), seat.getBuyerUserId(), valid);
    }
}
