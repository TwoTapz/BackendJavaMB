package com.maybank.cards.dto;

import com.maybank.cards.entity.CardStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CardUpdateRequest(
        @NotBlank @Size(max = 100) String holderName,
        @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal creditLimit,
        @NotBlank @Pattern(regexp = "[A-Z]{3}", message = "must be a 3-letter upper-case currency code, for example MYR") String currency,
        @NotNull CardStatus status,
        Long version) {
}
