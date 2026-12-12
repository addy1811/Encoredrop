package com.encoredrop.inventory.entity;


import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;


@Entity
@Table(name = "seats" , uniqueConstraints = @UniqueConstraint(columnNames = {"event_id", "seat_label"}))
public class Seat {
    @Id
    @GeneratedValue 
    private UUID id;
    
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private  Event event;

    @Column(name = "seat_label", nullable = false)
    private String seatLabel;
 
    @Column(name = "price_cents", nullable = false)
    private long priceCents;
 
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SeatStatus status = SeatStatus.AVAILABLE;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "held_by_order_id")
    private UUID heldByOrderId;
    
    @Column(name = "hold_expires_at")
    private Instant holdExpiresAt;

    // who is buying (set when the seat is held) and when it was sold; both stay null for pre-sold seats
    @Column(name = "buyer_user_id")
    private UUID buyerUserId;

    @Column(name = "sold_at")
    private Instant soldAt;

      protected Seat() {
        // JPA
    }
 
    public Seat(Event event, String seatLabel, long priceCents) {
        this.event = event;
        this.seatLabel = seatLabel;
        this.priceCents = priceCents;
    }

    public UUID getId(){
        return id;
    }

    public Event getEvent() {
        return event;
    }
 
    public String getSeatLabel() {
        return seatLabel;
    }
 
    public long getPriceCents() {
        return priceCents;
    }
 
    public SeatStatus getStatus() {
        return status;
    }
 
    public long getVersion() {
        return version;
    }

      public UUID getHeldByOrderId() {
        return heldByOrderId;
    }
 
    public Instant getHoldExpiresAt() {
        return holdExpiresAt;
    }

    public UUID getBuyerUserId() {
        return buyerUserId;
    }

    public Instant getSoldAt() {
        return soldAt;
    }

    public void hold(UUID holdId, Instant expiresAt) {
        hold(holdId, expiresAt, null);
    }

    public void hold(UUID holdId, Instant expiresAt, UUID buyerUserId) {
        this.status = SeatStatus.HELD;
        this.heldByOrderId = holdId;
        this.holdExpiresAt = expiresAt;
        this.buyerUserId = buyerUserId;
    }

    public void release(){
        this.status = SeatStatus.AVAILABLE;
        this.heldByOrderId = null;
        this.holdExpiresAt = null;
        this.buyerUserId = null;
    }

    public void markSold(){
         this.status = SeatStatus.SOLD;
         this.holdExpiresAt = null;
         this.soldAt = Instant.now();
    }
}