package com.encoredrop.inventory.service;

import com.encoredrop.inventory.config.SeatHoldProperties;
import com.encoredrop.inventory.dto.SeatHoldResponse;
import com.encoredrop.inventory.entity.Event;
import com.encoredrop.inventory.entity.Seat;
import com.encoredrop.inventory.entity.SeatStatus;
import com.encoredrop.inventory.exception.SeatNotFoundException;
import com.encoredrop.inventory.exception.SeatUnavailableException;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SeatHoldTransactionExecutorTest {

    @Mock SeatRepository seatRepository;

    SeatHoldTransactionExecutor executor;
    UUID seatId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        executor = new SeatHoldTransactionExecutor(seatRepository, new SeatHoldProperties(300));
    }

    private Seat newSeat() {
        Event event = new Event(UUID.randomUUID(), "n", "v", Instant.now(), Instant.now());
        return new Seat(event, "A-1", 5000);
    }

    @Test
    void holdsAnAvailableSeatAndReturnsTheHold() {
        Seat seat = newSeat();
        when(seatRepository.findById(seatId)).thenReturn(Optional.of(seat));

        SeatHoldResponse r = executor.holdIfAvailable(seatId);

        assertThat(seat.getStatus()).isEqualTo(SeatStatus.HELD);
        assertThat(r.holdId()).isNotNull();
        assertThat(seat.getHeldByOrderId()).isEqualTo(r.holdId());
        assertThat(r.expiredAt()).isAfter(Instant.now().plusSeconds(290));
        verify(seatRepository).save(seat);
    }

    @Test
    void refusesASeatThatIsAlreadyHeld() {
        Seat seat = newSeat();
        seat.hold(UUID.randomUUID(), Instant.now().plusSeconds(300));
        when(seatRepository.findById(seatId)).thenReturn(Optional.of(seat));

        assertThatThrownBy(() -> executor.holdIfAvailable(seatId)).isInstanceOf(SeatUnavailableException.class);
        verify(seatRepository, never()).save(any());
    }

    @Test
    void refusesASeatThatIsAlreadySold() {
        Seat seat = newSeat();
        seat.hold(UUID.randomUUID(), Instant.now().plusSeconds(300));
        seat.markSold();
        when(seatRepository.findById(seatId)).thenReturn(Optional.of(seat));

        assertThatThrownBy(() -> executor.holdIfAvailable(seatId)).isInstanceOf(SeatUnavailableException.class);
    }

    @Test
    void failsForAnUnknownSeat() {
        when(seatRepository.findById(seatId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> executor.holdIfAvailable(seatId)).isInstanceOf(SeatNotFoundException.class);
    }

    @Test
    void recordsWhoHeldTheSeat() {
        Seat seat = newSeat();
        UUID buyerId = UUID.randomUUID();
        when(seatRepository.findById(seatId)).thenReturn(Optional.of(seat));

        executor.holdIfAvailable(seatId, buyerId);

        assertThat(seat.getBuyerUserId()).isEqualTo(buyerId);
    }
}