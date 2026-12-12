package com.encoredrop.auth.exception;

/** The current password given when changing a password did not match. */
public class IncorrectPasswordException extends RuntimeException {
    public IncorrectPasswordException() {
        super("Current password is incorrect");
    }
}