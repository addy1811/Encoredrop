package com.encoredrop.auth.exception;

/** Same message whether the code is wrong or organizer sign-up is switched off. */
public class InvalidInviteCodeException extends RuntimeException {
    public InvalidInviteCodeException() {
        super("Invalid organizer invite code");
    }
}