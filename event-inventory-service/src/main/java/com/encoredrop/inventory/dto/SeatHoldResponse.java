package com.encoredrop.inventory.dto;


import java.time.Instant;
import java.util.UUID;

public record SeatHoldResponse(UUID seatId, UUID holdId, Instant expiredAt){}

