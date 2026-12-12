package com.encoredrop.auth.exception;
 
/** Deliberately vague — never says whether the email or the password was wrong. */
public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() {
        super("Invalid email or password");
    }
}
 