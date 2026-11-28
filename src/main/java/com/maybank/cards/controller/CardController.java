package com.maybank.cards.controller;

import com.maybank.cards.dto.CardCreateRequest;
import com.maybank.cards.dto.CardResponse;
import com.maybank.cards.dto.CardUpdateRequest;
import com.maybank.cards.dto.LimitConversionResponse;
import com.maybank.cards.dto.PageResponse;
import com.maybank.cards.service.CardLimitConversionService;
import com.maybank.cards.service.CardService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.Locale;

@RestController
@RequestMapping("/api/cards")
public class CardController {

    private final CardService cardService;
    private final CardLimitConversionService conversionService;

    public CardController(CardService cardService, CardLimitConversionService conversionService) {
        this.cardService = cardService;
        this.conversionService = conversionService;
    }

    @PostMapping
    public ResponseEntity<CardResponse> create(@Valid @RequestBody CardCreateRequest request) {
        CardResponse created = cardService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public CardResponse update(@PathVariable Long id, @Valid @RequestBody CardUpdateRequest request) {
        return cardService.update(id, request);
    }

    @GetMapping("/{id}")
    public CardResponse get(@PathVariable Long id) {
        return cardService.get(id);
    }

    @GetMapping
    public PageResponse<CardResponse> list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "asc") String direction) {
        Sort.Direction sortDirection = "desc".equalsIgnoreCase(direction) ? Sort.Direction.DESC : Sort.Direction.ASC;
        return cardService.list(page, sortBy, sortDirection);
    }

    @GetMapping("/{id}/limit-in")
    public LimitConversionResponse limitIn(
            @PathVariable Long id,
            @RequestParam @Pattern(regexp = "[A-Za-z]{3}", message = "must be a 3-letter currency code") String currency) {
        return conversionService.convert(id, currency.toUpperCase(Locale.ROOT));
    }
}
