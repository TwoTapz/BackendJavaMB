package com.maybank.cards.client;

import java.math.BigDecimal;
import java.time.Instant;

public record ExchangeRate(BigDecimal rate, Source source, Instant fetchedAt) {

    public enum Source {
        LIVE,
        CACHED
    }
}
