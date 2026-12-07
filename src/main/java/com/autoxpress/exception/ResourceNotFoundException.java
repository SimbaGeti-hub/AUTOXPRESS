package com.autoxpress.exception;

/** Thrown when a record is not found. The handler shows the branded 404 page. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
