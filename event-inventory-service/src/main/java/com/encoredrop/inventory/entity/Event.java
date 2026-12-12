package com.encoredrop.inventory.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity 
@Table(name = "events")
public class Event {
    
    @Id
    @GeneratedValue 
    private UUID id;

    @Column(name = "organizer_id", nullable = false)
    private  UUID organizerId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String venue;

    @Column(name = "event_time" , nullable = false)
    private Instant eventTime;

    @Column(name = "drop_time" , nullable = false)
    private Instant dropTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
      private EventStatus status = EventStatus.SCHEDULED;

    @Column(name = "created_at" , nullable = false)
      private Instant createdAt = Instant.now();

    protected Event(){
    //JPA
    }

    public Event(UUID organizerId, String name, String venue, Instant eventTime, Instant dropTime){
        this.organizerId = organizerId;
        this.name = name;
        this.venue = venue;
        this.eventTime = eventTime;
        this.dropTime = dropTime;
    } 
     public UUID getId() {
        return id;
    }
 
    public UUID getOrganizerId() {
        return organizerId;
    }
 
    public String getName() {
        return name;
    }
 
    public String getVenue() {
        return venue;
    }
 
    public Instant getEventTime() {
        return eventTime;
    }

    public Instant getDropTime(){
        return dropTime;
    }

    public EventStatus getStatus(){
        return status;
    }

    public void setStatus(EventStatus status){
        this.status = status;
    }

    public Instant getCreatedAt(){
        return createdAt;
    }
}
