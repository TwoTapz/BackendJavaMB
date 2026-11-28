package com.maybank.cards.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.maybank.cards.exception.ExternalServiceException;
import com.maybank.cards.exception.InvalidRequestException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ExchangeRateClient {

    private static final Logger log = LoggerFactory.getLogger(ExchangeRateClient.class);

    private final RestClient restClient;
    private final Map<String, CachedRates> lastKnownRates = new ConcurrentHashMap<>();

    public ExchangeRateClient(@Qualifier("exchangeRateRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public ExchangeRate getRate(String from, String to) {
        if (from.equals(to)) {
            return new ExchangeRate(BigDecimal.ONE, ExchangeRate.Source.LIVE, Instant.now());
        }

        CachedRates rates;
        ExchangeRate.Source source = ExchangeRate.Source.LIVE;
        try {
            ProviderResponse body = restClient.get()
                    .uri("/v6/latest/{base}", from)
                    .retrieve()
                    .body(ProviderResponse.class);
            if (body == null || !"success".equalsIgnoreCase(body.result()) || body.rates() == null) {
                throw new RestClientException("Unexpected response from the exchange-rate service");
            }
            rates = new CachedRates(body.rates(), Instant.now());
            lastKnownRates.put(from, rates);
        } catch (RestClientException ex) {
            rates = lastKnownRates.get(from);
            if (rates == null) {
                HttpStatus status = ex instanceof ResourceAccessException
                        ? HttpStatus.GATEWAY_TIMEOUT : HttpStatus.BAD_GATEWAY;
                throw new ExternalServiceException(status,
                        "The exchange-rate service is unavailable. Try again later.", ex);
            }
            log.warn("Exchange-rate call failed, using the last known rates for {}: {}", from, ex.getMessage());
            source = ExchangeRate.Source.CACHED;
        }

        BigDecimal rate = rates.rates().get(to);
        if (rate == null) {
            throw new InvalidRequestException("Unsupported currency: " + to + ".");
        }
        return new ExchangeRate(rate, source, rates.fetchedAt());
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ProviderResponse(String result, Map<String, BigDecimal> rates) {
    }

    private record CachedRates(Map<String, BigDecimal> rates, Instant fetchedAt) {
    }
}
