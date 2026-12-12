package com.encoredrop.inventory.exception;

import com.encoredrop.inventory.dto.ErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(SeatUnavailableException.class)
    public ResponseEntity<ErrorResponse> handleSeatUnavailable(SeatUnavailableException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse("SEAT_UNAVAILABLE", e.getMessage()));
    }

    @ExceptionHandler(InvalidAdmissionException.class)
    public ResponseEntity<ErrorResponse> handleInvalidAdmission(InvalidAdmissionException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(new ErrorResponse("INVALID_ADMISSION", e.getMessage()));
    }

    @ExceptionHandler(SeatNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleSeatNotFound(SeatNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse("SEAT_NOT_FOUND", e.getMessage()));
    }

    /** Creating an event: bad input (400), not logged in (401) or not an organizer (403). */
    @ExceptionHandler(EventApiException.class)
    public ResponseEntity<ErrorResponse> handleEventApi(EventApiException e) {
        return ResponseEntity.status(e.status()).body(new ErrorResponse(e.code(), e.getMessage()));
    }

    /** Malformed JSON, for example a date that is not ISO-8601. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse("BAD_REQUEST", "The request body could not be read. Check the dates and numbers."));
    }

    /**
     * Belt-and-suspenders case: the Redisson lock should prevent this from
     * ever firing under normal operation, but if a lock somehow expired
     * mid-operation (see docs/ARCHITECTURE.md section 4.2), JPA's
     * optimistic-lock check is the second line of defense that catches it.
     */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> handleOptimisticLock(ObjectOptimisticLockingFailureException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse("CONCURRENT_MODIFICATION", "Seat was modified concurrently - please retry."));
    }
}