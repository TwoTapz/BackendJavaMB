package com.maybank.cards.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("external.exchange-rate")
public record ExchangeRateProperties(String baseUrl, Duration connectTimeout, Duration readTimeout) {
}
