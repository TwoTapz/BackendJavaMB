package com.maybank.cards.exception;

import org.springframework.http.HttpStatus;

public class CardNotFoundException extends ApiException {

    public CardNotFoundException(Long id) {
        super(HttpStatus.NOT_FOUND, "Card " + id + " was not found.");
    }
}
