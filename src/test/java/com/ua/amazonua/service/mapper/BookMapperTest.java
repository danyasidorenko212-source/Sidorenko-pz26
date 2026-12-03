package com.ua.amazonua.service.mapper;

import com.ua.amazonua.domain.Characteristic;
import com.ua.amazonua.domain.Book;
import com.ua.amazonua.web.dto.CharacteristicDto;
import com.ua.amazonua.web.dto.BookCardDto;
import com.ua.amazonua.web.dto.BookDetailDto;
import com.ua.amazonua.web.dto.BookRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** UNIT-тест мапера domain → DTO та DTO → domain. */
class BookMapperTest {

    private final BookMapper mapper = new BookMapper();

    private Book sample() {
        return new Book(1L, "Миша", new BigDecimal("749.00"), "/images/m.svg",
                List.of("/images/m.svg"), "Опис", "Периферія",
                List.of(new Characteristic("Вага", "59 г")));
    }

    @Test
    void toCard_takesOnlyCardFields() {
        BookCardDto card = mapper.toCard(sample());

        assertThat(card.id()).isEqualTo(1L);
        assertThat(card.title()).isEqualTo("Миша");
        assertThat(card.price()).isEqualByComparingTo("749.00");
        assertThat(card.imageUrl()).isEqualTo("/images/m.svg");
    }

    @Test
    void toDetail_copiesImagesAndCharacteristics() {
        BookDetailDto detail = mapper.toDetail(sample());

        assertThat(detail.images()).containsExactly("/images/m.svg");
        assertThat(detail.description()).isEqualTo("Опис");
        assertThat(detail.characteristics()).hasSize(1);
        assertThat(detail.characteristics().get(0).value()).isEqualTo("59 г");
    }

    @Test
    void toDomain_mapsRequestFields() {
        BookRequest request = new BookRequest("Клавіатура", new BigDecimal("1890.50"),
                "/images/k.svg", List.of("/images/k.svg"), "Опис клавіатури", "Периферія",
                List.of(new CharacteristicDto("Підсвітка", "RGB")));

        Book book = mapper.toDomain(request);

        assertThat(book.getId()).isNull();
        assertThat(book.getTitle()).isEqualTo("Клавіатура");
        assertThat(book.getGenre()).isEqualTo("Периферія");
        assertThat(book.getCharacteristics()).hasSize(1);
        assertThat(book.getCharacteristics().get(0).getValue()).isEqualTo("RGB");
    }
}
