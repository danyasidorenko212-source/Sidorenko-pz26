package com.ua.amazonua.web.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Дані для СТОРІНКИ товару: усі фото, опис і характеристики.
 *
 * ШАР: web/dto. Повертається з {@code GET /api/books/{id}}.
 */
public record BookDetailDto(
        Long id,
        String title,
        BigDecimal price,
        String imageUrl,
        List<String> images,
        String description,
        String genre,
        List<CharacteristicDto> characteristics
) {
}
