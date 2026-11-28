package com.maybank.cards.dto;

import com.maybank.cards.entity.Card;
import com.maybank.cards.entity.CardStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CardResponse(
        Long id,
        String maskedNumber,
        String holderName,
        BigDecimal creditLimit,
        String currency,
        CardStatus status,
        Long version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    public static CardResponse from(Card card) {
        return new CardResponse(card.getId(), card.getMaskedNumber(), card.getHolderName(), card.getCreditLimit(),
                card.getCurrency(), card.getStatus(), card.getVersion(), card.getCreatedAt(), card.getUpdatedAt());
    }
}
