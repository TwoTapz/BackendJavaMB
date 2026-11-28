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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CardServiceTest {

    @Mock
    CardRepository repository;

    @InjectMocks
    CardService service;

    @Test
    void createStoresOnlyTheMaskedNumberAndDefaultsToActive() {
        when(repository.save(any(Card.class))).thenAnswer(call -> call.getArgument(0));

        CardResponse response = service.create(
                new CardCreateRequest("4111111111111111", " Aziz ", new BigDecimal("5000.00"), "MYR", null));

        ArgumentCaptor<Card> saved = ArgumentCaptor.forClass(Card.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getMaskedNumber()).isEqualTo("************1111");
        assertThat(response.maskedNumber()).doesNotContain("4111");
        assertThat(response.holderName()).isEqualTo("Aziz");
        assertThat(response.status()).isEqualTo(CardStatus.ACTIVE);
    }

    @Test
    void updateChangesEditableFields() {
        Card card = existingCard(1L, 0L);
        when(repository.findById(1L)).thenReturn(Optional.of(card));
        when(repository.saveAndFlush(card)).thenReturn(card);

        CardResponse response = service.update(1L,
                new CardUpdateRequest("New Name", new BigDecimal("9000.00"), "USD", CardStatus.BLOCKED, 0L));

        assertThat(response.holderName()).isEqualTo("New Name");
        assertThat(response.creditLimit()).isEqualByComparingTo("9000.00");
        assertThat(response.status()).isEqualTo(CardStatus.BLOCKED);
    }

    @Test
    void updateWithStaleVersionIsRejected() {
        when(repository.findById(1L)).thenReturn(Optional.of(existingCard(1L, 3L)));

        assertThatThrownBy(() -> service.update(1L,
                new CardUpdateRequest("Name", BigDecimal.TEN, "MYR", CardStatus.ACTIVE, 2L)))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void updateOfMissingCardThrowsNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(99L,
                new CardUpdateRequest("Name", BigDecimal.TEN, "MYR", CardStatus.ACTIVE, null)))
                .isInstanceOf(CardNotFoundException.class);
    }

    @Test
    void getMissingCardThrowsNotFound() {
        when(repository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(5L)).isInstanceOf(CardNotFoundException.class);
    }

    @Test
    void listAsksForTenRecordsPerPage() {
        Page<Card> page = new PageImpl<>(List.of(existingCard(1L, 0L)));
        when(repository.findAll(any(Pageable.class))).thenReturn(page);

        PageResponse<CardResponse> response = service.list(2, "holderName", Sort.Direction.DESC);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(10);
        assertThat(pageable.getValue().getSort().getOrderFor("holderName").getDirection()).isEqualTo(Sort.Direction.DESC);
        assertThat(response.content()).hasSize(1);
    }

    @Test
    void sortingByIdDoesNotRepeatTheIdColumn() {
        when(repository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        service.list(0, "id", Sort.Direction.ASC);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(pageable.capture());
        assertThat(pageable.getValue().getSort().stream().map(Sort.Order::getProperty)).containsExactly("id");
    }

    @Test
    void listRejectsUnknownSortField() {
        assertThatThrownBy(() -> service.list(0, "maskedNumber; DROP TABLE cards", Sort.Direction.ASC))
                .isInstanceOf(InvalidRequestException.class);
    }

    private static Card existingCard(Long id, Long version) {
        Card card = new Card();
        ReflectionTestUtils.setField(card, "id", id);
        ReflectionTestUtils.setField(card, "version", version);
        card.setMaskedNumber("************1111");
        card.setHolderName("Aziz");
        card.setCreditLimit(new BigDecimal("5000.00"));
        card.setCurrency("MYR");
        card.setStatus(CardStatus.ACTIVE);
        return card;
    }
}
