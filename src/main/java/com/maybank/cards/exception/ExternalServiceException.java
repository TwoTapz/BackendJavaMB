package com.maybank.cards.exception;

import org.springframework.http.HttpStatus;

public class ExternalServiceException extends ApiException {

    public ExternalServiceException(HttpStatus status, String message, Throwable cause) {
        super(status, message, cause);
    }
}
