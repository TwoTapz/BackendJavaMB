package com.maybank.cards.dto;

import com.maybank.cards.entity.CardStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CardCreateRequest(
        @NotBlank @Pattern(regexp = "\\d{13,19}", message = "must be 13 to 19 digits") String cardNumber,
        @NotBlank @Size(max = 100) String holderName,
        @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal creditLimit,
        @NotBlank @Pattern(regexp = "[A-Z]{3}", message = "must be a 3-letter upper-case currency code, for example MYR") String currency,
        CardStatus status) {
}
