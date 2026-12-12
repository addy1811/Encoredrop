package com.encoredrop.inventory.service;

import com.encoredrop.inventory.dto.SalesReportResponse;
import com.encoredrop.inventory.entity.Event;
import com.encoredrop.inventory.entity.Seat;
import com.encoredrop.inventory.exception.EventApiException;
import com.encoredrop.inventory.exception.SeatNotFoundException;
import com.encoredrop.inventory.repository.EventRepository;
import com.encoredrop.inventory.repository.SeatRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SalesServiceTest {

    @Mock EventRepository eventRepository;
    @Mock SeatRepository seatRepository;

    SalesService service;
    UUID organizerId = UUID.randomUUID();
    UUID eventId = UUID.randomUUID();
    Event event = new Event(organizerId, "Test Concert", "Arena", Instant.now().plusSeconds(86_400), Instant.now());

    @BeforeEach
    void setUp() {
        service = new SalesService(eventRepository, seatRepository);
    }

    private Seat available(String label) {
        return new Seat(event, label, 5000);
    }

    private Seat held(String label, UUID buyer) {
        Seat seat = available(label);
        seat.hold(UUID.randomUUID(), Instant.now().plusSeconds(300), buyer);
        return seat;
    }

    private Seat sold(String label, UUID buyer) {
        Seat seat = held(label, buyer);
        seat.markSold();
        return seat;
    }

    private Seat preSold(String label) {
        Seat seat = available(label);
        seat.markSold();
        return seat;
    }

    private void givenSeats(Seat... seats) {
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(seatRepository.findByEventId(eventId)).thenReturn(List.of(seats));
    }

    @Test
    void countsSeatsAndOnlyCountsRevenueFromRealBuyers() {
        givenSeats(sold("A-1", UUID.randomUUID()), sold("A-2", UUID.randomUUID()), preSold("A-3"),
                held("A-4", UUID.randomUUID()), available("A-5"), available("A-6"));

        SalesReportResponse report = service.report(eventId, organizerId, false);

        assertThat(report.eventName()).isEqualTo("Test Concert");
        assertThat(report.totalSeats()).isEqualTo(6);
        assertThat(report.soldSeats()).isEqualTo(3);
        assertThat(report.heldSeats()).isEqualTo(1);
        assertThat(report.availableSeats()).isEqualTo(2);
        assertThat(report.onlineRevenueCents()).isEqualTo(10_000);
        assertThat(report.sales()).hasSize(3);
    }

    @Test
    void preSoldSeatsAppearWithoutABuyer() {
        givenSeats(preSold("A-1"));

        SalesReportResponse.Sale sale = service.report(eventId, organizerId, false).sales().get(0);

        assertThat(sale.seatLabel()).isEqualTo("A-1");
        assertThat(sale.buyerUserId()).isNull();
    }

    @Test
    void salesAreListedNewestFirstWithUnknownTimesLast() {
        UUID buyer = UUID.randomUUID();
        Seat older = sold("A-1", buyer);
        Seat newer = sold("A-2", buyer);
        Seat unknown = sold("A-3", buyer);
        ReflectionTestUtils.setField(older, "soldAt", Instant.parse("2026-10-01T10:00:00Z"));
        ReflectionTestUtils.setField(newer, "soldAt", Instant.parse("2026-10-02T10:00:00Z"));
        ReflectionTestUtils.setField(unknown, "soldAt", null);
        givenSeats(older, unknown, newer);

        List<String> order = service.report(eventId, organizerId, false).sales().stream()
                .map(sale -> sale.seatLabel()).toList();

        assertThat(order).containsExactly("A-2", "A-1", "A-3");
    }

    @Test
    void anotherOrganizerCannotSeeTheSales() {
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));

        assertThatThrownBy(() -> service.report(eventId, UUID.randomUUID(), false))
                .isInstanceOfSatisfying(EventApiException.class,
                        e -> assertThat(e.status()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void anAdminCanSeeAnyEvent() {
        givenSeats(available("A-1"));

        assertThat(service.report(eventId, UUID.randomUUID(), true).totalSeats()).isEqualTo(1);
    }

    @Test
    void anUnknownEventIsNotFound() {
        when(eventRepository.findById(eventId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.report(eventId, organizerId, false))
                .isInstanceOf(SeatNotFoundException.class);
    }
}