package com.maybank.cards.service;

import com.maybank.cards.client.ExchangeRate;
import com.maybank.cards.client.ExchangeRateClient;
import com.maybank.cards.dto.CardResponse;
import com.maybank.cards.dto.LimitConversionResponse;
import org.springframework.stereotype.Service;

import java.math.RoundingMode;

/**
 * Nested call: our API reads the card, then calls a third-party API for the exchange rate.
 * This class is deliberately not @Transactional. The card read runs in its own short transaction inside
 * CardService and finishes before the slow HTTP call starts, so a slow third party cannot hold a database
 * connection open and exhaust the pool. Nothing is written here, so there is nothing to roll back.
 */
@Service
public class CardLimitConversionService {

    private final CardService cardService;
    private final ExchangeRateClient exchangeRateClient;

    public CardLimitConversionService(CardService cardService, ExchangeRateClient exchangeRateClient) {
        this.cardService = cardService;
        this.exchangeRateClient = exchangeRateClient;
    }

    public LimitConversionResponse convert(Long cardId, String targetCurrency) {
        CardResponse card = cardService.get(cardId);
        ExchangeRate exchangeRate = exchangeRateClient.getRate(card.currency(), targetCurrency);
        return new LimitConversionResponse(
                card.id(),
                card.maskedNumber(),
                card.creditLimit(),
                card.currency(),
                targetCurrency,
                exchangeRate.rate(),
                card.creditLimit().multiply(exchangeRate.rate()).setScale(2, RoundingMode.HALF_UP),
                exchangeRate.source().name(),
                exchangeRate.fetchedAt());
    }
}
