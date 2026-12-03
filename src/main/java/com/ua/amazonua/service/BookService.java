package com.ua.amazonua.service;

import com.ua.amazonua.web.dto.PageDto;
import com.ua.amazonua.web.dto.BookCardDto;
import com.ua.amazonua.web.dto.BookDetailDto;
import com.ua.amazonua.web.dto.BookRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;

/**
 * Контракт сервісу товарів (бізнес-логіка).
 *
 * ШАР: service (абстракція). Контролер залежить від цього інтерфейсу, а не
 * від реалізації — DIP. Це ж полегшує тести (можна підставити мок/стаб).
 *
 * Заняття 1/2: до читання (findAll/findById з 1/1) додано повний CRUD —
 * створення, оновлення, видалення — та фільтр за категорією.
 */
public interface BookService {

    /** Список товарів для карток; якщо genre != null — лише цієї категорії. */
    List<BookCardDto> findAll(String genre);

    /**
     * Фільтр/пошук для панелі фільтрів: категорія + діапазон ціни + текстовий пошук.
     * Усі критерії опційні (null = не застосовувати). Текстовий пошук — примітивний (LIKE).
     */
    List<BookCardDto> search(String genre, BigDecimal minPrice, BigDecimal maxPrice, String q);

    /**
     * Заняття 2/2: ПАГІНОВАНИЙ фільтр/пошук. Ті самі опційні критерії, але повертає ОДНУ
     * сторінку карток разом із метаданими ({@link PageDto}): номер/розмір сторінки,
     * загальна кількість записів і сторінок. Параметри сторінки й сортування несе Pageable.
     */
    PageDto<BookCardDto> searchPage(String genre, BigDecimal minPrice, BigDecimal maxPrice,
                                       String q, Pageable pageable);

    /**
     * Заняття 2/4: ПОВНОТЕКСТОВИЙ пошук за назвою/описом із ранжуванням за релевантністю
     * (засобами PostgreSQL). На відміну від LIKE, знаходить за нормалізованим текстом.
     */
    List<BookCardDto> searchFullText(String q);

    /**
     * Заняття 2/4: ВЕКТОРНИЙ (семантичний) пошук — найсхожіші за ЗМІСТОМ товари (pgvector).
     * Запит перетворюється на вектор, і БД знаходить найближчі ембединги товарів.
     */
    List<BookCardDto> searchSemantic(String q);

    /** Список унікальних категорій (для випадаючого списку фільтра). */
    List<String> findCategories();

    /** Заняття 2/2 (оглядово): рядки SQL-view «товари зі знижкою». */
    List<BookCardDto> findDiscounted();

    /** Заняття 2/2: ПАГІНОВАНИЙ перелік товарів зі знижкою (сторінка карток + метадані). */
    PageDto<BookCardDto> findDiscountedPage(Pageable pageable);

    /** Заняття 2/2 (оглядово): кількість товарів у категорії, порахована збереженою функцією. */
    long countByGenre(String genre);

    /** Один товар з повними деталями; кидає BookNotFoundException, якщо нема. */
    BookDetailDto findById(Long id);

    /** Створити товар; повертає створений із призначеним id. */
    BookDetailDto create(BookRequest request);

    /** Оновити товар за id; кидає BookNotFoundException, якщо нема. */
    BookDetailDto update(Long id, BookRequest request);

    /** Видалити товар за id; кидає BookNotFoundException, якщо нема. */
    void delete(Long id);
}
