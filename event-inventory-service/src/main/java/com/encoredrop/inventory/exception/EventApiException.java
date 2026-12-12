package com.encoredrop.inventory.exception;

import org.springframework.http.HttpStatus;

/** An error the caller can fix: carries the HTTP status and a stable error code for the client. */
public class EventApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    private EventApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static EventApiException invalid(String message) {
        return new EventApiException(HttpStatus.BAD_REQUEST, "INVALID_EVENT", message);
    }

    public static EventApiException unauthorized(String message) {
        return new EventApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", message);
    }

    public static EventApiException forbidden(String message) {
        return new EventApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }
}