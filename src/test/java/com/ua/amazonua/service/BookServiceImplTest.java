package com.ua.amazonua.service;

import com.ua.amazonua.domain.Characteristic;
import com.ua.amazonua.domain.Book;
import com.ua.amazonua.exception.BookNotFoundException;
import com.ua.amazonua.repository.BookRepository;
import com.ua.amazonua.service.embedding.HashingEmbeddingService;
import com.ua.amazonua.service.mapper.BookMapper;
import com.ua.amazonua.web.dto.BookCardDto;
import com.ua.amazonua.web.dto.BookDetailDto;
import com.ua.amazonua.web.dto.BookRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * UNIT-тест сервісу: репозиторій замокано, маппер справжній.
 * Перевіряємо лише логіку BookServiceImpl. (Повніше про тести — на 1/4.)
 */
class BookServiceImplTest {

    private final BookRepository repository = mock(BookRepository.class);
    private final BookMapper mapper = new BookMapper();
    // EmbeddingService справжній (чистий, без залежностей) — ембединг рахується, але repository замокано
    private final BookService service =
            new BookServiceImpl(repository, mapper, new HashingEmbeddingService());

    private Book sampleBook() {
        return new Book(
                1L, "Навушники", new BigDecimal("1299.00"),
                "/images/h.svg",
                List.of("/images/h.svg", "/images/h2.svg"),
                "Опис", "Аудіо",
                List.of(new Characteristic("Колір", "Чорний"))
        );
    }

    private BookRequest sampleRequest() {
        return new BookRequest("Миша", new BigDecimal("749.00"), "/images/m.svg",
                List.of("/images/m.svg"), "Опис миші", "Периферія", List.of());
    }

    @Test
    void findAll_withoutGenre_mapsAllBooksToCards() {
        // findAll(null) делегує в search(null, null, null, null)
        when(repository.search(null, null, null, null)).thenReturn(List.of(sampleBook()));

        List<BookCardDto> cards = service.findAll(null);

        assertThat(cards).hasSize(1);
        assertThat(cards.get(0).title()).isEqualTo("Навушники");
    }

    @Test
    void search_withGenre_delegatesToRepository() {
        when(repository.search("Аудіо", null, null, null)).thenReturn(List.of(sampleBook()));

        List<BookCardDto> cards = service.search("Аудіо", null, null, null);

        assertThat(cards).hasSize(1);
        verify(repository).search("Аудіо", null, null, null);
    }

    @Test
    void search_normalizesBlankParamsToNull() {
        when(repository.search(null, null, null, null)).thenReturn(List.of(sampleBook()));

        service.search("  ", null, null, "  ");   // порожні → null

        verify(repository).search(null, null, null, null);
    }

    @Test
    void findById_returnsDetailWithImagesAndCharacteristics() {
        when(repository.findById(1L)).thenReturn(Optional.of(sampleBook()));

        BookDetailDto detail = service.findById(1L);

        assertThat(detail.id()).isEqualTo(1L);
        assertThat(detail.images()).hasSize(2);
        assertThat(detail.characteristics().get(0).title()).isEqualTo("Колір");
    }

    @Test
    void findById_throwsWhenNotFound() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(999L))
                .isInstanceOf(BookNotFoundException.class);
    }

    @Test
    void create_savesBookWithoutId() {
        when(repository.save(any(Book.class))).thenAnswer(inv -> {
            Book p = inv.getArgument(0);
            p.setId(5L);
            return p;
        });

        BookDetailDto created = service.create(sampleRequest());

        assertThat(created.id()).isEqualTo(5L);
        assertThat(created.title()).isEqualTo("Миша");
    }

    @Test
    void update_existingBook_keepsId() {
        when(repository.findById(1L)).thenReturn(Optional.of(sampleBook()));
        when(repository.save(any(Book.class))).thenAnswer(inv -> inv.getArgument(0));

        BookDetailDto updated = service.update(1L, sampleRequest());

        assertThat(updated.id()).isEqualTo(1L);
        assertThat(updated.title()).isEqualTo("Миша");
    }

    @Test
    void update_missingBook_throws() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(999L, sampleRequest()))
                .isInstanceOf(BookNotFoundException.class);
    }

    @Test
    void delete_existingBook_ok() {
        when(repository.deleteById(1L)).thenReturn(true);

        service.delete(1L);

        verify(repository).deleteById(1L);
    }

    @Test
    void delete_missingBook_throws() {
        when(repository.deleteById(999L)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(999L))
                .isInstanceOf(BookNotFoundException.class);
    }
}
