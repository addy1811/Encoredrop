package com.encoredrop.inventory.service;

import com.encoredrop.inventory.entity.Seat;
import com.encoredrop.inventory.entity.SeatStatus;
import com.encoredrop.inventory.repository.SeatRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service 
public class SeatStatusService {
    
    private static final Logger log = LoggerFactory.getLogger(SeatStatusService.class);

    private final SeatRepository seatRepository;

    public SeatStatusService(SeatRepository seatRepository){
           this.seatRepository = seatRepository;
    }
    
    @Transactional
    public void confirmSale(UUID seatId, UUID holdId) {
        Seat seat = seatRepository.findById(seatId).orElse(null);
        if (seat == null) {
            log.error("OrderConfirmed for unknown seat {}", seatId);
            return;
        }
 
        boolean sameHold = holdId.equals(seat.getHeldByOrderId());
 
        if (seat.getStatus() == SeatStatus.SOLD && sameHold) {
            log.info("Seat {} already SOLD, ignoring duplicate OrderConfirmed", seatId);
            return;
        }
 
        if (seat.getStatus() == SeatStatus.HELD && sameHold) {
            seat.markSold();
            seatRepository.save(seat);
            log.info("Seat {} is now SOLD", seatId);
            return;
        }
 
        // Payment succeeded but the hold is gone (it timed out first, or the
        // seat was re-held). A real system would trigger a refund here; for
        // this MVP it's surfaced loudly rather than silently ignored.
        log.error("Order paid for seat {} but hold {} is no longer valid (status={}) — needs refund/manual review",
                seatId, holdId, seat.getStatus());
    }
 
    @Transactional
    public void releaseHold(UUID seatId, UUID holdId) {
        Seat seat = seatRepository.findById(seatId).orElse(null);
        if (seat == null) {
            log.error("SeatReleaseRequested for unknown seat {}", seatId);
            return;
        }
 
        if (seat.getStatus() == SeatStatus.HELD && holdId.equals(seat.getHeldByOrderId())) {
            seat.release();
            seatRepository.save(seat);
            log.info("Seat {} released back to AVAILABLE after failed payment", seatId);
        } else {
            log.info("Nothing to release for seat {} (status={}) — already released, expired, or re-held",
                    seatId, seat.getStatus());
        }
    }
}
