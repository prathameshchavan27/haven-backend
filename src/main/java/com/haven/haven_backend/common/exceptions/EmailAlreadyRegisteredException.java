package com.haven.haven_backend.common.exceptions;

public class EmailAlreadyRegisteredException extends RuntimeException {
    // Deliberately generic: the response must not echo the email back.
    public EmailAlreadyRegisteredException() {
        super("Unable to create an account with the provided details.");
    }
}
