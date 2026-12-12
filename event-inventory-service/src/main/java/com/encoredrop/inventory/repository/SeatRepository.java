package com.encoredrop.inventory.repository;

import com.encoredrop.inventory.entity.Seat;
import com.encoredrop.inventory.entity.SeatStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SeatRepository extends JpaRepository<Seat, UUID> {
    List<Seat> findByEventId(UUID eventId);

    List<Seat> findByStatusAndHoldExpiresAtBefore(SeatStatus status, Instant cutoff);

    // open-in-view is off, so Seat.event (LAZY) must be loaded explicitly when
    // it is read outside a transaction (SeatHoldService does this).
    @Query("select s from Seat s join fetch s.event where s.id = :id")
    Optional<Seat> findWithEventById(@Param("id") UUID id);
}
