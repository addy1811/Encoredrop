package com.encoredrop.inventory.service;

import com.encoredrop.inventory.dto.SalesReportResponse;
import com.encoredrop.inventory.entity.Event;
import com.encoredrop.inventory.entity.Seat;
import com.encoredrop.inventory.entity.SeatStatus;
import com.encoredrop.inventory.exception.EventApiException;
import com.encoredrop.inventory.exception.SeatNotFoundException;
import com.encoredrop.inventory.repository.EventRepository;
import com.encoredrop.inventory.repository.SeatRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class SalesService {

    private final EventRepository eventRepository;
    private final SeatRepository seatRepository;

    public SalesService(EventRepository eventRepository, SeatRepository seatRepository) {
        this.eventRepository = eventRepository;
        this.seatRepository = seatRepository;
    }

    /** An organizer may only see events they created; an admin may see all of them. */
    @Transactional(readOnly = true)
    public SalesReportResponse report(UUID eventId, UUID viewerId, boolean admin) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new SeatNotFoundException("No event with id " + eventId));
        if (!admin && !event.getOrganizerId().equals(viewerId)) {
            throw EventApiException.forbidden("You can only view sales for your own events.");
        }

        List<Seat> seats = seatRepository.findByEventId(eventId);
        List<Seat> sold = seats.stream().filter(seat -> seat.getStatus() == SeatStatus.SOLD).toList();
        int held = (int) seats.stream().filter(seat -> seat.getStatus() == SeatStatus.HELD).count();
        long onlineRevenue = sold.stream()
                .filter(seat -> seat.getBuyerUserId() != null)
                .mapToLong(seat -> seat.getPriceCents())
                .sum();

        List<SalesReportResponse.Sale> sales = sold.stream()
                .sorted(Comparator.comparing((Seat seat) -> seat.getSoldAt(), Comparator.nullsLast(Comparator.reverseOrder())))
                .map(seat -> new SalesReportResponse.Sale(
                        seat.getSeatLabel(), seat.getPriceCents(), seat.getBuyerUserId(), seat.getSoldAt()))
                .toList();

        return new SalesReportResponse(event.getName(), seats.size(), sold.size(), held,
                seats.size() - sold.size() - held, onlineRevenue, sales);
    }
}