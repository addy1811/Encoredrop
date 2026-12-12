package com.encoredrop.inventory.service;

import com.encoredrop.inventory.dto.SeatHoldResponse;
import com.encoredrop.inventory.entity.Seat;
import com.encoredrop.inventory.exception.InvalidAdmissionException;
import com.encoredrop.inventory.exception.SeatNotFoundException;
import com.encoredrop.inventory.exception.SeatUnavailableException;
import com.encoredrop.inventory.repository.SeatRepository;
import com.encoredrop.inventory.security.AdmissionTokenValidator;
import io.jsonwebtoken.Claims;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * See docs/ARCHITECTURE.md section 4.2 for the full rationale. Short version:
 *
 * Two admitted users could both try to hold the same seat at the same
 * instant. The Redisson RLock on "lock:seat:{seatId}" serializes those two
 * attempts — whoever gets the lock first sees AVAILABLE and holds it;
 * the second sees HELD (once the first releases the lock) and gets a
 * SeatUnavailableException.
 *
 * The JPA @Version field on Seat (checked inside SeatHoldTransactionExecutor)
 * is a second, independent safety net: even if the Redisson lock were
 * somehow bypassed (e.g. a lock lease expiring mid-operation under extreme
 * clock skew — a deliberately unlikely but not impossible edge case), the
 * database-level optimistic lock still prevents two concurrent UPDATEs
 * from both succeeding.
 */
@Service
public class SeatHoldService {

    private static final String LOCK_KEY_PREFIX = "lock:seat:";
    private static final long LOCK_WAIT_SECONDS = 5;   // how long to wait to acquire the lock
    private static final long LOCK_LEASE_SECONDS = 10; // how long we can hold it before auto-release

    private final SeatRepository seatRepository;
    private final AdmissionTokenValidator tokenValidator;
    private final RedissonClient redissonClient;
    private final SeatHoldTransactionExecutor transactionExecutor;

    public SeatHoldService(SeatRepository seatRepository,
                            AdmissionTokenValidator tokenValidator,
                            RedissonClient redissonClient,
                            SeatHoldTransactionExecutor transactionExecutor) {
        this.seatRepository = seatRepository;
        this.tokenValidator = tokenValidator;
        this.redissonClient = redissonClient;
        this.transactionExecutor = transactionExecutor;
    }

    public SeatHoldResponse holdSeat(UUID seatId, String admissionToken) {
        Seat seat = seatRepository.findWithEventById(seatId)
                .orElseThrow(() -> new SeatNotFoundException("No seat with id " + seatId));

        String eventId = seat.getEvent().getId().toString();
        Optional<Claims> claims = tokenValidator.validate(admissionToken, eventId);
        if (claims.isEmpty()) {
            throw new InvalidAdmissionException(
                    "No valid waiting-room admission for this event — join the queue first.");
        }

        RLock lock = redissonClient.getLock(LOCK_KEY_PREFIX + seatId);
        boolean acquired;
        try {
            acquired = lock.tryLock(LOCK_WAIT_SECONDS, LOCK_LEASE_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SeatUnavailableException("Interrupted while attempting to hold seat " + seatId);
        }

        if (!acquired) {
            // Someone else is actively holding the lock on this exact seat
            // right now — treat it the same as "seat unavailable" rather
            // than making the caller wait indefinitely.
            throw new SeatUnavailableException("Seat " + seatId + " is being processed by another request — try again.");
        }

        try {
            return transactionExecutor.holdIfAvailable(seatId, buyerIdOf(claims.get()));
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /** The admission token's subject is the user id. A non-UUID subject must not make the hold fail. */
    private UUID buyerIdOf(Claims claims) {
        String subject = claims.getSubject();
        if (subject == null) {
            return null;
        }
        try {
            return UUID.fromString(subject);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}