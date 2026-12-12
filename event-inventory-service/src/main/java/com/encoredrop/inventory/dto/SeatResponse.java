package com.encoredrop.inventory.dto;


import com.encoredrop.inventory.entity.Seat;
import com.encoredrop.inventory.entity.SeatStatus;

import java.util.UUID;

public record SeatResponse(
      UUID id,
      String seatLabel,
      long priceCents,
      SeatStatus status
 ) {
    /*One place, reusable ,  You control exactly what the client sees,  Only change the from() method */
   public static SeatResponse from(Seat seat){
    return new SeatResponse(seat.getId(), seat.getSeatLabel(), seat.getPriceCents(), seat.getStatus());
   }
}
