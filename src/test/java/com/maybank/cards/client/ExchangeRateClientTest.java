package com.maybank.cards.client;

import com.maybank.cards.exception.ExternalServiceException;
import com.maybank.cards.exception.InvalidRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ExchangeRateClientTest {

    private static final String URL = "https://rates.test/v6/latest/MYR";
    private static final String OK_BODY = "{\"result\":\"success\",\"base_code\":\"MYR\",\"rates\":{\"MYR\":1,\"USD\":0.25}}";

    private MockRestServiceServer server;
    private ExchangeRateClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://rates.test");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new ExchangeRateClient(builder.build());
    }

    @Test
    void returnsLiveRate() {
        server.expect(requestTo(URL)).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(OK_BODY, MediaType.APPLICATION_JSON));

        ExchangeRate rate = client.getRate("MYR", "USD");

        assertThat(rate.rate()).isEqualByComparingTo("0.25");
        assertThat(rate.source()).isEqualTo(ExchangeRate.Source.LIVE);
    }

    @Test
    void sameCurrencyNeedsNoCall() {
        assertThat(client.getRate("MYR", "MYR").rate()).isEqualByComparingTo("1");
        server.verify();
    }

    @Test
    void thirdPartyErrorWithoutCacheGivesBadGateway() {
        server.expect(requestTo(URL)).andRespond(withServerError());

        assertThatThrownBy(() -> client.getRate("MYR", "USD"))
                .isInstanceOfSatisfying(ExternalServiceException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void networkFailureWithoutCacheGivesGatewayTimeout() {
        server.expect(requestTo(URL)).andRespond(request -> {
            throw new IOException("Read timed out");
        });

        assertThatThrownBy(() -> client.getRate("MYR", "USD"))
                .isInstanceOfSatisfying(ExternalServiceException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.GATEWAY_TIMEOUT));
    }

    @Test
    void fallsBackToLastKnownRateWhenThirdPartyFails() {
        server.expect(requestTo(URL)).andRespond(withSuccess(OK_BODY, MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL)).andRespond(withServerError());

        client.getRate("MYR", "USD");
        ExchangeRate fallback = client.getRate("MYR", "USD");

        assertThat(fallback.source()).isEqualTo(ExchangeRate.Source.CACHED);
        assertThat(fallback.rate()).isEqualByComparingTo("0.25");
    }

    @Test
    void unknownTargetCurrencyIsABadRequest() {
        server.expect(requestTo(URL)).andRespond(withSuccess(OK_BODY, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.getRate("MYR", "ZZZ")).isInstanceOf(InvalidRequestException.class);
    }
}
