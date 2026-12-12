package com.encoredrop.inventory.service;

import com.encoredrop.inventory.dto.EventRequest;
import com.encoredrop.inventory.entity.Event;
import com.encoredrop.inventory.entity.EventStatus;
import com.encoredrop.inventory.entity.Seat;
import com.encoredrop.inventory.entity.SeatStatus;
import com.encoredrop.inventory.exception.EventApiException;
import com.encoredrop.inventory.repository.EventRepository;
import com.encoredrop.inventory.repository.SeatRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {

    @Mock EventRepository eventRepository;
    @Mock SeatRepository seatRepository;
    @Captor ArgumentCaptor<List<Seat>> seatsCaptor;

    EventService service;
    UUID organizerId = UUID.randomUUID();
    Instant eventTime = Instant.now().plus(Duration.ofDays(7));
    Instant dropTime = Instant.now().plus(Duration.ofHours(1));

    @BeforeEach
    void setUp() {
        service = new EventService(eventRepository, seatRepository);
    }

    private EventRequest request(int seatCount, Integer soldPercent) {
        return new EventRequest("Test Concert", "Arena", eventTime, dropTime, seatCount, 5000L, soldPercent);
    }

    private List<Seat> createAndCaptureSeats(EventRequest request) {
        when(eventRepository.save(any(Event.class))).thenAnswer(i -> i.getArgument(0));
        service.create(organizerId, request);
        verify(seatRepository).saveAll(seatsCaptor.capture());
        return seatsCaptor.getValue();
    }

    private long count(List<Seat> seats, SeatStatus status) {
        return seats.stream().filter(seat -> seat.getStatus() == status).count();
    }

    // ---- seats ----

    @Test
    void createsTheRequestedNumberOfUniquelyLabelledSeats() {
        List<Seat> seats = createAndCaptureSeats(request(800, 0));

        assertThat(seats).hasSize(800);
        assertThat(seats.stream().map(Seat::getSeatLabel).collect(Collectors.toSet())).hasSize(800);
        assertThat(seats).allSatisfy(seat -> assertThat(seat.getPriceCents()).isEqualTo(5000L));
        assertThat(count(seats, SeatStatus.AVAILABLE)).isEqualTo(800);
    }

    @Test
    void preSellsTheRequestedShareOfSeats() {
        List<Seat> seats = createAndCaptureSeats(request(800, 25));

        assertThat(count(seats, SeatStatus.SOLD)).isEqualTo(200);
        assertThat(count(seats, SeatStatus.AVAILABLE)).isEqualTo(600);
    }

    @Test
    void aMissingSoldPercentageMeansNothingIsPreSold() {
        List<Seat> seats = createAndCaptureSeats(request(100, null));

        assertThat(count(seats, SeatStatus.SOLD)).isZero();
    }

    @Test
    void aThousandSeatsFitInRowsAToZ() {
        List<Seat> seats = createAndCaptureSeats(request(1000, 0));

        Set<String> rows = seats.stream().map(seat -> seat.getSeatLabel().split("-")[0]).collect(Collectors.toSet());
        assertThat(seats).hasSize(1000);
        assertThat(rows).hasSize(26).allSatisfy(row -> assertThat(row).matches("[A-Z]"));
    }

    // ---- status ----

    @Test
    void anEventThatGoesOnSaleLaterIsScheduled() {
        when(eventRepository.save(any(Event.class))).thenAnswer(i -> i.getArgument(0));

        Event event = service.create(organizerId, request(10, 0));

        assertThat(event.getStatus()).isEqualTo(EventStatus.SCHEDULED);
        assertThat(event.getOrganizerId()).isEqualTo(organizerId);
    }

    @Test
    void anEventWhoseSaleHasAlreadyStartedIsLive() {
        when(eventRepository.save(any(Event.class))).thenAnswer(i -> i.getArgument(0));
        EventRequest r = new EventRequest("Test Concert", "Arena", eventTime, Instant.now().minusSeconds(60), 10, 5000L, 0);

        assertThat(service.create(organizerId, r).getStatus()).isEqualTo(EventStatus.LIVE);
    }

    // ---- validation: nothing is saved ----

    private void assertRejected(EventRequest request, String message) {
        assertThatThrownBy(() -> service.create(organizerId, request))
                .isInstanceOf(EventApiException.class)
                .hasMessageContaining(message);
        verifyNoInteractions(eventRepository, seatRepository);
    }

    @Test
    void rejectsABlankName() {
        assertRejected(new EventRequest(" ", "Arena", eventTime, dropTime, 10, 5000L, 0), "name");
    }

    @Test
    void rejectsABlankVenue() {
        assertRejected(new EventRequest("Test", "", eventTime, dropTime, 10, 5000L, 0), "Venue");
    }

    @Test
    void rejectsMissingTimes() {
        assertRejected(new EventRequest("Test", "Arena", null, null, 10, 5000L, 0), "required");
    }

    @Test
    void rejectsAnEventInThePast() {
        assertRejected(new EventRequest("Test", "Arena", Instant.now().minusSeconds(60), dropTime.minus(Duration.ofDays(30)), 10, 5000L, 0), "future");
    }

    @Test
    void rejectsASaleThatStartsAfterTheEvent() {
        assertRejected(new EventRequest("Test", "Arena", eventTime, eventTime.plusSeconds(60), 10, 5000L, 0), "before the event");
    }

    @Test
    void rejectsTooFewOrTooManyTickets() {
        assertRejected(request(0, 0), "between 1 and 1000");
        assertRejected(request(1001, 0), "between 1 and 1000");
        assertRejected(new EventRequest("Test", "Arena", eventTime, dropTime, null, 5000L, 0), "between 1 and 1000");
    }

    @Test
    void rejectsAPriceOfZeroOrLess() {
        assertRejected(new EventRequest("Test", "Arena", eventTime, dropTime, 10, 0L, 0), "Price");
    }

    @Test
    void rejectsAnOutOfRangeSoldPercentage() {
        assertRejected(request(10, 91), "between 0 and 90");
        assertRejected(request(10, -1), "between 0 and 90");
    }
}