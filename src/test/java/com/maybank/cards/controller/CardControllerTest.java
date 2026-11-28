package com.maybank.cards.controller;

import com.maybank.cards.dto.CardResponse;
import com.maybank.cards.dto.LimitConversionResponse;
import com.maybank.cards.dto.PageResponse;
import com.maybank.cards.entity.CardStatus;
import com.maybank.cards.exception.CardNotFoundException;
import com.maybank.cards.exception.ExternalServiceException;
import com.maybank.cards.service.CardLimitConversionService;
import com.maybank.cards.service.CardService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CardController.class)
class CardControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    CardService cardService;

    @MockitoBean
    CardLimitConversionService conversionService;

    private static CardResponse sampleCard() {
        LocalDateTime now = LocalDateTime.of(2026, 11, 29, 10, 0);
        return new CardResponse(1L, "************1111", "Aziz", new BigDecimal("5000.00"), "MYR",
                CardStatus.ACTIVE, 0L, now, now);
    }

    @Test
    void createReturns201WithLocationAndMaskedNumber() throws Exception {
        when(cardService.create(any())).thenReturn(sampleCard());

        mockMvc.perform(post("/api/cards").contentType(MediaType.APPLICATION_JSON).content("""
                        {"cardNumber":"4111111111111111","holderName":"Aziz","creditLimit":5000.00,"currency":"MYR"}"""))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/cards/1"))
                .andExpect(jsonPath("$.maskedNumber").value("************1111"))
                .andExpect(jsonPath("$.cardNumber").doesNotExist());
    }

    @Test
    void createWithBadInputReturns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/cards").contentType(MediaType.APPLICATION_JSON).content("""
                        {"cardNumber":"12","holderName":"","creditLimit":-1,"currency":"my"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request validation failed."))
                .andExpect(jsonPath("$.errors.cardNumber").exists())
                .andExpect(jsonPath("$.errors.holderName").exists())
                .andExpect(jsonPath("$.errors.creditLimit").exists())
                .andExpect(jsonPath("$.errors.currency").exists());
    }

    @Test
    void getMissingCardReturns404ProblemBody() throws Exception {
        when(cardService.get(9L)).thenThrow(new CardNotFoundException(9L));

        mockMvc.perform(get("/api/cards/9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Not Found"))
                .andExpect(jsonPath("$.detail").value("Card 9 was not found."));
    }

    @Test
    void listReturnsPageMetadata() throws Exception {
        when(cardService.list(eq(1), eq("id"), eq(Sort.Direction.ASC)))
                .thenReturn(new PageResponse<>(List.of(sampleCard()), 1, 10, 11, 2, true));

        mockMvc.perform(get("/api/cards").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(11))
                .andExpect(jsonPath("$.content[0].id").value(1));
    }

    @Test
    void listWithNegativePageReturns400() throws Exception {
        mockMvc.perform(get("/api/cards").param("page", "-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void limitInReturnsConvertedAmount() throws Exception {
        when(conversionService.convert(1L, "USD")).thenReturn(new LimitConversionResponse(
                1L, "************1111", new BigDecimal("5000.00"), "MYR", "USD",
                new BigDecimal("0.25"), new BigDecimal("1250.00"), "LIVE", Instant.parse("2026-11-29T02:00:00Z")));

        mockMvc.perform(get("/api/cards/1/limit-in").param("currency", "usd"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.convertedLimit").value(1250.00))
                .andExpect(jsonPath("$.rateSource").value("LIVE"));
    }

    @Test
    void limitInReturns502WhenThirdPartyFails() throws Exception {
        when(conversionService.convert(1L, "USD")).thenThrow(new ExternalServiceException(
                HttpStatus.BAD_GATEWAY, "The exchange-rate service is unavailable. Try again later.", null));

        mockMvc.perform(get("/api/cards/1/limit-in").param("currency", "USD"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value("The exchange-rate service is unavailable. Try again later."));
    }

    @Test
    void limitInWithoutCurrencyReturns400() throws Exception {
        mockMvc.perform(get("/api/cards/1/limit-in"))
                .andExpect(status().isBadRequest());
    }
}
