package com.encoredrop.inventory.service;

import com.encoredrop.inventory.entity.Event;
import com.encoredrop.inventory.entity.Seat;
import com.encoredrop.inventory.entity.SeatStatus;
import com.encoredrop.inventory.repository.SeatRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SeatStatusServiceTest {

    @Mock SeatRepository seatRepository;

    SeatStatusService service;
    UUID seatId = UUID.randomUUID();
    UUID holdId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new SeatStatusService(seatRepository);
    }

    private Seat heldSeat() {
        Event event = new Event(UUID.randomUUID(), "n", "v", Instant.now(), Instant.now());
        Seat seat = new Seat(event, "A-1", 5000);
        seat.hold(holdId, Instant.now().plusSeconds(300));
        return seat;
    }

    @Test
    void confirmSaleMarksTheHeldSeatSold() {
        Seat seat = heldSeat();
        when(seatRepository.findById(seatId)).thenReturn(Optional.of(seat));

        service.confirmSale(seatId, holdId);

        assertThat(seat.getStatus()).isEqualTo(SeatStatus.SOLD);
        verify(seatRepository).save(seat);
    }

    @Test
    void duplicateConfirmationIsIgnored() {
        Seat seat = heldSeat();
        when(seatRepository.findById(seatId)).thenReturn(Optional.of(seat));

        service.confirmSale(seatId, holdId);
        service.confirmSale(seatId, holdId);

        assertThat(seat.getStatus()).isEqualTo(SeatStatus.SOLD);
        verify(seatRepository, times(1)).save(seat);
    }

    @Test
    void confirmationWithAStaleHoldDoesNotSellTheSeat() {
        Seat seat = heldSeat();
        when(seatRepository.findById(seatId)).thenReturn(Optional.of(seat));

        service.confirmSale(seatId, UUID.randomUUID());

        assertThat(seat.getStatus()).isEqualTo(SeatStatus.HELD);
        verify(seatRepository, never()).save(any());
    }

    @Test
    void confirmationForAnUnknownSeatIsIgnored() {
        when(seatRepository.findById(seatId)).thenReturn(Optional.empty());

        service.confirmSale(seatId, holdId);

        verify(seatRepository, never()).save(any());
    }

    @Test
    void releaseHoldFreesTheSeatWhenTheHoldMatches() {
        Seat seat = heldSeat();
        when(seatRepository.findById(seatId)).thenReturn(Optional.of(seat));

        service.releaseHold(seatId, holdId);

        assertThat(seat.getStatus()).isEqualTo(SeatStatus.AVAILABLE);
        assertThat(seat.getHeldByOrderId()).isNull();
        verify(seatRepository).save(seat);
    }

    @Test
    void releaseHoldIgnoresADifferentHold() {
        Seat seat = heldSeat();
        when(seatRepository.findById(seatId)).thenReturn(Optional.of(seat));

        service.releaseHold(seatId, UUID.randomUUID());

        assertThat(seat.getStatus()).isEqualTo(SeatStatus.HELD);
        verify(seatRepository, never()).save(any());
    }

    @Test
    void aSoldSeatKeepsItsBuyerAndGetsASaleTime() {
        UUID buyerId = UUID.randomUUID();
        Seat seat = heldSeat();
        seat.hold(holdId, Instant.now().plusSeconds(300), buyerId);
        when(seatRepository.findById(seatId)).thenReturn(Optional.of(seat));

        service.confirmSale(seatId, holdId);

        assertThat(seat.getBuyerUserId()).isEqualTo(buyerId);
        assertThat(seat.getSoldAt()).isNotNull();
    }

    @Test
    void releasingASeatForgetsTheBuyer() {
        Seat seat = heldSeat();
        seat.hold(holdId, Instant.now().plusSeconds(300), UUID.randomUUID());
        when(seatRepository.findById(seatId)).thenReturn(Optional.of(seat));

        service.releaseHold(seatId, holdId);

        assertThat(seat.getBuyerUserId()).isNull();
    }
}