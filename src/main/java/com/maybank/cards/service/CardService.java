package com.maybank.cards.service;

import com.maybank.cards.dto.CardCreateRequest;
import com.maybank.cards.dto.CardResponse;
import com.maybank.cards.dto.CardUpdateRequest;
import com.maybank.cards.dto.PageResponse;
import com.maybank.cards.entity.Card;
import com.maybank.cards.entity.CardStatus;
import com.maybank.cards.exception.CardNotFoundException;
import com.maybank.cards.exception.InvalidRequestException;
import com.maybank.cards.repository.CardRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
public class CardService {

    public static final int PAGE_SIZE = 10;
    private static final Set<String> SORTABLE_FIELDS = Set.of("id", "holderName", "creditLimit", "createdAt");

    private final CardRepository cardRepository;

    public CardService(CardRepository cardRepository) {
        this.cardRepository = cardRepository;
    }

    @Transactional
    public CardResponse create(CardCreateRequest request) {
        Card card = new Card();
        card.setMaskedNumber(mask(request.cardNumber()));
        card.setHolderName(request.holderName().trim());
        card.setCreditLimit(request.creditLimit());
        card.setCurrency(request.currency());
        card.setStatus(request.status() != null ? request.status() : CardStatus.ACTIVE);
        return CardResponse.from(cardRepository.save(card));
    }

    @Transactional
    public CardResponse update(Long id, CardUpdateRequest request) {
        Card card = cardRepository.findById(id).orElseThrow(() -> new CardNotFoundException(id));
        if (request.version() != null && !request.version().equals(card.getVersion())) {
            throw new ObjectOptimisticLockingFailureException(Card.class, id);
        }
        card.setHolderName(request.holderName().trim());
        card.setCreditLimit(request.creditLimit());
        card.setCurrency(request.currency());
        card.setStatus(request.status());
        return CardResponse.from(cardRepository.saveAndFlush(card));
    }

    @Transactional(readOnly = true)
    public CardResponse get(Long id) {
        return cardRepository.findById(id)
                .map(CardResponse::from)
                .orElseThrow(() -> new CardNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<CardResponse> list(int page, String sortBy, Sort.Direction direction) {
        if (!SORTABLE_FIELDS.contains(sortBy)) {
            throw new InvalidRequestException("sortBy must be one of " + SORTABLE_FIELDS + ".");
        }
        Sort sort = Sort.by(direction, sortBy);
        if (!"id".equals(sortBy)) {
            sort = sort.and(Sort.by(Sort.Direction.ASC, "id"));
        }
        Page<Card> result = cardRepository.findAll(PageRequest.of(page, PAGE_SIZE, sort));
        return PageResponse.from(result.map(CardResponse::from));
    }

    static String mask(String cardNumber) {
        int visible = 4;
        return "*".repeat(cardNumber.length() - visible) + cardNumber.substring(cardNumber.length() - visible);
    }
}
