package com.encoredrop.inventory.service;

import com.encoredrop.inventory.config.SeatHoldProperties;
import com.encoredrop.inventory.dto.SeatHoldResponse;
import com.encoredrop.inventory.entity.Seat;
import com.encoredrop.inventory.entity.SeatStatus;
import com.encoredrop.inventory.exception.SeatNotFoundException;
import com.encoredrop.inventory.exception.SeatUnavailableException;
import com.encoredrop.inventory.repository.SeatRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Split out from SeatHoldService deliberately: @Transactional only works
 * through Spring's proxy, and a proxy is never invoked on a call from one
 * method to another *within the same class* (self-invocation) — that call
 * just goes directly to the real object, silently skipping the transaction
 * entirely. Putting the @Transactional method in its own injected bean is
 * the standard fix, not a style preference.
 */
@Component
public class SeatHoldTransactionExecutor {

    private final SeatRepository seatRepository;
    private final SeatHoldProperties properties;

    public SeatHoldTransactionExecutor(SeatRepository seatRepository, SeatHoldProperties properties) {
        this.seatRepository = seatRepository;
        this.properties = properties;
    }

    /**
     * Runs inside a DB transaction so the read-check-write is atomic with
     * respect to the database. Called while SeatHoldService is still
     * holding the Redisson lock — the lock guards cross-instance
     * concurrency, this transaction (plus Seat's @Version) guards the
     * database itself. See docs/ARCHITECTURE.md section 4.2.
     */
    @Transactional
    public SeatHoldResponse holdIfAvailable(UUID seatId, UUID buyerUserId) {
        Seat seat = seatRepository.findById(seatId)
                .orElseThrow(() -> new SeatNotFoundException("Seat disappeared mid-hold: " + seatId));

        if (seat.getStatus() != SeatStatus.AVAILABLE) {
            throw new SeatUnavailableException("Seat " + seatId + " is already " + seat.getStatus());
        }

        UUID holdId = UUID.randomUUID();
        Instant expiresAt = Instant.now().plusSeconds(properties.ttlSeconds());
        seat.hold(holdId, expiresAt, buyerUserId);
        seatRepository.save(seat);

        return new SeatHoldResponse(seat.getId(), holdId, expiresAt);
    }

    /** Hold without recording who the buyer is. */
    public SeatHoldResponse holdIfAvailable(UUID seatId) {
        return holdIfAvailable(seatId, null);
    }
}