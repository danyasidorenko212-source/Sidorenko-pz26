package com.ua.amazonua.service.mapper;

import com.ua.amazonua.domain.Characteristic;
import com.ua.amazonua.domain.Book;
import com.ua.amazonua.web.dto.CharacteristicDto;
import com.ua.amazonua.web.dto.BookCardDto;
import com.ua.amazonua.web.dto.BookDetailDto;
import com.ua.amazonua.web.dto.BookRequest;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Перетворення доменного {@link Book} у DTO.
 *
 * ШАР: service/mapper. Винесено ОКРЕМО від сервісу (SRP): сервіс відповідає
 * за бізнес-логіку, маппер — лише за перетворення форматів.
 * Коли мапінгів побільшає, тут буде одне місце для всіх.
 */
@Component
public class BookMapper {

    public BookCardDto toCard(Book book) {
        return new BookCardDto(
                book.getId(),
                book.getTitle(),
                book.getPrice(),
                book.getImageUrl()
        );
    }

    public BookDetailDto toDetail(Book book) {
        List<CharacteristicDto> characteristics = book.getCharacteristics().stream()
                .map(c -> new CharacteristicDto(c.getTitle(), c.getValue()))
                .toList();
        // Копіюємо images у новий список (матеріалізуємо ліниву JPA-колекцію в межах
        // транзакції) — інакше в DTO потрапив би лінивий проксі, і JSON-серіалізація
        // поза сесією впала б LazyInitializationException.
        List<String> images = book.getImages() == null ? List.of() : List.copyOf(book.getImages());
        return new BookDetailDto(
                book.getId(),
                book.getTitle(),
                book.getPrice(),
                book.getImageUrl(),
                images,
                book.getDescription(),
                book.getGenre(),
                characteristics
        );
    }

    /**
     * Вхідний DTO → доменний об'єкт (для створення/оновлення).
     * id не встановлюємо тут: при створенні його призначить репозиторій,
     * при оновленні — встановить сервіс зі шляху запиту.
     */
    public Book toDomain(BookRequest request) {
        List<Characteristic> characteristics = request.characteristics() == null
                ? List.of()
                : request.characteristics().stream()
                        .map(c -> new Characteristic(c.title(), c.value()))
                        .toList();
        Book book = new Book();
        book.setTitle(request.title());
        book.setPrice(request.price());
        book.setImageUrl(request.imageUrl());
        book.setImages(request.images());
        book.setDescription(request.description());
        book.setGenre(request.genre());
        book.setCharacteristics(characteristics);
        return book;
    }
}
