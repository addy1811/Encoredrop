package com.encoredrop.inventory.scheduler;

import com.encoredrop.inventory.entity.Seat;
import com.encoredrop.inventory.entity.SeatStatus;
import com.encoredrop.inventory.repository.SeatRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Covers the "user holds a seat, then abandons checkout" failure scenario
 * from docs/ARCHITECTURE.md section 5. Runs every 30s regardless of the
 * configured hold TTL — a fixed sweep interval, independent of how long
 * any individual hold lasts.
 */
@Component
public class SeatHoldExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(SeatHoldExpiryScheduler.class);

    private final SeatRepository seatRepository;

    public SeatHoldExpiryScheduler(SeatRepository seatRepository) {
        this.seatRepository = seatRepository;
    }

    @Scheduled(fixedDelay = 30_000)
    @Transactional
    public void releaseExpiredHolds() {
        List<Seat> expired = seatRepository.findByStatusAndHoldExpiresAtBefore(
                SeatStatus.HELD, Instant.now());

        if (expired.isEmpty()) {
            return;
        }

        for (Seat seat : expired) {
            seat.release();
        }
        seatRepository.saveAll(expired);

        log.info("Released {} expired seat hold(s)", expired.size());
    }
}