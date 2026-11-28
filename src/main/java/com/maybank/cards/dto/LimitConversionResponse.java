package com.maybank.cards.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record LimitConversionResponse(
        Long cardId,
        String maskedNumber,
        BigDecimal creditLimit,
        String fromCurrency,
        String toCurrency,
        BigDecimal rate,
        BigDecimal convertedLimit,
        String rateSource,
        Instant rateFetchedAt) {
}
