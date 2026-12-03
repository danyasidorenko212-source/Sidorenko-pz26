package com.ua.amazonua.web;

import com.ua.amazonua.service.BookService;
import com.ua.amazonua.web.dto.PageDto;
import com.ua.amazonua.web.dto.BookCardDto;
import com.ua.amazonua.web.dto.BookDetailDto;
import com.ua.amazonua.web.dto.BookRequest;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST API товарів.
 *
 * ШАР: web. Залежить лише від {@link BookService} (інтерфейсу) — DIP.
 * Відповідає тільки за HTTP: прийняти запит, повернути DTO. Жодної логіки.
 *
 * Заняття 1/2 — повний CRUD у пам'яті:
 *   GET    /api/books              → список карток (опц. ?genre=...)
 *   GET    /api/books/{id}         → один товар з деталями
 *   POST   /api/books              → створити товар        (201 Created)
 *   PUT    /api/books/{id}         → оновити товар         (200 OK)
 *   DELETE /api/books/{id}         → видалити товар        (204 No Content)
 */
@RestController
@RequestMapping("/api/books")
public class BookController {

    private final BookService bookService;

    public BookController(BookService bookService) {
        this.bookService = bookService;
    }

    /**
     * Перелік товарів із панеллю фільтрів: усі параметри опційні.
     *   ?genre=  — фільтр за категорією
     *   ?minPrice= &maxPrice=  — діапазон ціни
     *   ?q=         — текстовий пошук за назвою (примітивний LIKE — див. README заняття)
     */
    @GetMapping
    public List<BookCardDto> list(@RequestParam(required = false) String genre,
                                     @RequestParam(required = false) BigDecimal minPrice,
                                     @RequestParam(required = false) BigDecimal maxPrice,
                                     @RequestParam(required = false) String q) {
        return bookService.search(genre, minPrice, maxPrice, q);
    }

    /**
     * Заняття 2/2: ПАГІНОВАНИЙ перелік із тими самими фільтрами + пагінація/сортування.
     * Параметри сторінки Spring збирає у {@link Pageable} автоматично:
     *   ?page=  — номер сторінки (з 0, типово 0)
     *   ?size=  — розмір сторінки (типово 20)
     *   ?sort=  — поле сортування, напр. ?sort=price,asc або ?sort=title,desc
     * Повертає {@link PageDto}: вміст сторінки + метадані (totalElements, totalPages).
     */
    @GetMapping("/page")
    public PageDto<BookCardDto> page(@RequestParam(required = false) String genre,
                                        @RequestParam(required = false) BigDecimal minPrice,
                                        @RequestParam(required = false) BigDecimal maxPrice,
                                        @RequestParam(required = false) String q,
                                        Pageable pageable) {
        return bookService.searchPage(genre, minPrice, maxPrice, q, pageable);
    }

    /** Унікальні категорії — для випадаючого списку фільтра на UI. */
    @GetMapping("/categories")
    public List<String> categories() {
        return bookService.findCategories();
    }

    /**
     * Заняття 2/4: пошук товарів із перемиканням РЕЖИМУ:
     *   ?mode=fts     (за замовчуванням) — повнотекстовий пошук за СЛОВАМИ (tsvector);
     *   ?mode=vector  — векторний пошук за ЗМІСТОМ (pgvector, оператор {@code <->}).
     * Маршрут оголошено перед {@code /{id}} (сталий сегмент раніше за змінну).
     */
    @GetMapping("/search")
    public List<BookCardDto> search(@RequestParam String q,
                                       @RequestParam(defaultValue = "fts") String mode) {
        return "vector".equalsIgnoreCase(mode)
                ? bookService.searchSemantic(q)
                : bookService.searchFullText(q);
    }

    /**
     * Заняття 2/2 (оглядово): перелік товарів зі знижкою — читання SQL-view (VIEW).
     * View створює міграція Liquibase; застосунок лише читає його.
     */
    @GetMapping("/discounted")
    public List<BookCardDto> discounted() {
        return bookService.findDiscounted();
    }

    /** Заняття 2/2: ПАГІНОВАНИЙ перелік товарів зі знижкою (?page=&size=&sort=). */
    @GetMapping("/discounted/page")
    public PageDto<BookCardDto> discountedPage(Pageable pageable) {
        return bookService.findDiscountedPage(pageable);
    }

    /**
     * Заняття 2/2 (оглядово): кількість товарів у категорії, порахована збереженою
     * ФУНКЦІЄЮ в самій БД (count_books_by_genre).
     */
    @GetMapping("/count")
    public long countByGenre(@RequestParam String genre) {
        return bookService.countByGenre(genre);
    }

    @GetMapping("/{id}")
    public BookDetailDto getOne(@PathVariable Long id) {
        return bookService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookDetailDto create(@Valid @RequestBody BookRequest request) {
        return bookService.create(request);
    }

    @PutMapping("/{id}")
    public BookDetailDto update(@PathVariable Long id, @Valid @RequestBody BookRequest request) {
        return bookService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        bookService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
