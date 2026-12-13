package com.haven.haven_backend.common.exceptions;

public class InvalidStateTransitionException extends RuntimeException {
    public InvalidStateTransitionException(String name, String name1) {
        super(String.format("Invalid state transition from %s to %s", name, name1));
    }
}
