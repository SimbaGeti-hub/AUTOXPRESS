package com.autoxpress.exception;

/** A business rule was broken. The message is written for the user and is shown in a red toast. */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
