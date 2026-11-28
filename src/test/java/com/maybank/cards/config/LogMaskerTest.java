package com.maybank.cards.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LogMaskerTest {

    @Test
    void masksCardNumberInsideJsonAndKeepsLastFourDigits() {
        String masked = LogMasker.maskCardNumbers("{\"cardNumber\":\"4111111111111111\",\"holderName\":\"Aziz\"}");

        assertThat(masked).isEqualTo("{\"cardNumber\":\"************1111\",\"holderName\":\"Aziz\"}");
        assertThat(masked).doesNotContain("4111111111111111");
    }

    @Test
    void leavesShortNumbersAlone() {
        assertThat(LogMasker.maskCardNumbers("{\"id\":42,\"creditLimit\":5000.00}"))
                .isEqualTo("{\"id\":42,\"creditLimit\":5000.00}");
    }

    @Test
    void redactsCredentialHeaders() {
        assertThat(LogMasker.headerValue("Authorization", "Bearer abc")).isEqualTo("[REDACTED]");
        assertThat(LogMasker.headerValue("Content-Type", "application/json")).isEqualTo("application/json");
    }

    @Test
    void truncatesLongText() {
        assertThat(LogMasker.truncate("abcdefghij", 4)).startsWith("abcd...[truncated 6 chars]");
    }
}
