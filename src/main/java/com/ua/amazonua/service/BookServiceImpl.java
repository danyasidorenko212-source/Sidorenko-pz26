package com.ua.amazonua.service;

import com.ua.amazonua.domain.Book;
import com.ua.amazonua.exception.BookNotFoundException;
import com.ua.amazonua.repository.BookRepository;
import com.ua.amazonua.service.embedding.EmbeddingService;
import com.ua.amazonua.service.mapper.BookMapper;
import com.ua.amazonua.web.dto.PageDto;
import com.ua.amazonua.web.dto.BookCardDto;
import com.ua.amazonua.web.dto.BookDetailDto;
import com.ua.amazonua.web.dto.BookRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Реалізація {@link BookService}.
 *
 * ШАР: service (реалізація). Залежить від АБСТРАКЦІЙ:
 *  - {@link BookRepository} (інтерфейс сховища) — DIP,
 *  - {@link BookMapper} (мапінг у DTO) — SRP.
 * Залежності приходять через конструктор (IoC/DI).
 *
 * {@code @Transactional(readOnly = true)} на рівні класу тримає Hibernate-сесію
 * відкритою на час методу — тому мапінг у DTO встигає завантажити ліниві (LAZY)
 * колекції (images, characteristics) ДО закриття сесії. Без цього (і з open-in-view=false)
 * виникала б LazyInitializationException. Методи, що ЗМІНЮЮТЬ дані, перекривають це
 * на звичайну (read-write) транзакцію. Детально транзакції — на занятті 2/6.
 */
@Service
@Transactional(readOnly = true)
public class BookServiceImpl implements BookService {

    private final BookRepository repository;
    private final BookMapper mapper;
    private final EmbeddingService embeddingService;

    public BookServiceImpl(BookRepository repository, BookMapper mapper,
                              EmbeddingService embeddingService) {
        this.repository = repository;
        this.mapper = mapper;
        this.embeddingService = embeddingService;
    }

    @Override
    public List<BookCardDto> findAll(String genre) {
        // лишаємо для сумісності з попередніми заняттями; делегуємо в загальний пошук
        return search(genre, null, null, null);
    }

    @Override
    public List<BookCardDto> search(String genre, BigDecimal minPrice, BigDecimal maxPrice, String q) {
        // порожні значення нормалізуємо в null, щоб відповідна умова не застосовувалась
        String cat = (genre == null || genre.isBlank()) ? null : genre;
        String query = (q == null || q.isBlank()) ? null : q;
        return repository.search(cat, minPrice, maxPrice, query).stream()
                .map(mapper::toCard)
                .toList();
    }

    @Override
    public List<BookCardDto> searchFullText(String q) {
        if (q == null || q.isBlank()) {
            return List.of();   // порожній запит — порожній результат
        }
        return repository.searchFullText(q).stream()
                .map(mapper::toCard)
                .toList();
    }

    /** Скільки найсхожіших товарів показувати у векторному пошуку. */
    private static final int VECTOR_SEARCH_LIMIT = 8;
    /**
     * Поріг L2-відстані: товари, далі за який, у результат не потрапляють (щоб не показувати
     * зовсім несхожі). Ембединги нормалізовані, тож відстань у діапазоні [0, 2]; ~1.2 відсікає
     * явно несхоже, лишаючи близьке за словами/змістом.
     */
    private static final double VECTOR_MAX_DISTANCE = 1.2;

    @Override
    public List<BookCardDto> searchSemantic(String q) {
        if (q == null || q.isBlank()) {
            return List.of();
        }
        // запит → вектор (той самий EmbeddingService, що й для товарів) → найближчі у pgvector,
        // але лише ближчі за поріг і не більше ліміту
        String queryVector = embeddingService.toVectorLiteral(embeddingService.embed(q));
        return repository.searchByVector(queryVector, VECTOR_MAX_DISTANCE, VECTOR_SEARCH_LIMIT).stream()
                .map(mapper::toCard)
                .toList();
    }

    @Override
    public PageDto<BookCardDto> searchPage(String genre, BigDecimal minPrice,
                                              BigDecimal maxPrice, String q, Pageable pageable) {
        String cat = (genre == null || genre.isBlank()) ? null : genre;
        String query = (q == null || q.isBlank()) ? null : q;
        Page<Book> page = repository.searchPage(cat, minPrice, maxPrice, query, pageable);
        // Spring-тип Page мапимо у власний вузький PageDto: вміст карток + метадані сторінки
        List<BookCardDto> content = page.getContent().stream().map(mapper::toCard).toList();
        return new PageDto<>(content, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    @Override
    public List<String> findCategories() {
        return repository.findCategories();
    }

    @Override
    public List<BookCardDto> findDiscounted() {
        // рядок view (id, title, price, image_url) → картка
        return repository.findDiscounted().stream()
                .map(r -> new BookCardDto(r.id(), r.title(), r.price(), r.imageUrl()))
                .toList();
    }

    @Override
    public PageDto<BookCardDto> findDiscountedPage(Pageable pageable) {
        // без сортування пагінація по поданню недетермінована — за замовчуванням упорядковуємо за ціною
        Pageable effective = pageable.getSort().isSorted()
                ? pageable
                : org.springframework.data.domain.PageRequest.of(
                        pageable.getPageNumber(), pageable.getPageSize(),
                        org.springframework.data.domain.Sort.by("price").ascending());
        var page = repository.findDiscountedPage(effective);
        List<BookCardDto> content = page.getContent().stream()
                .map(r -> new BookCardDto(r.id(), r.title(), r.price(), r.imageUrl()))
                .toList();
        return new PageDto<>(content, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    @Override
    public long countByGenre(String genre) {
        return repository.countByGenreFunction(genre);
    }

    @Override
    public BookDetailDto findById(Long id) {
        Book book = repository.findById(id)
                .orElseThrow(() -> new BookNotFoundException(id));
        return mapper.toDetail(book);
    }

    @Override
    @Transactional   // read-write: метод змінює дані
    public BookDetailDto create(BookRequest request) {
        Book book = mapper.toDomain(request);
        book.setId(null);                 // id призначить репозиторій
        Book saved = repository.save(book);
        storeEmbedding(saved);               // порахувати й зберегти ембединг (pgvector)
        return mapper.toDetail(saved);
    }

    @Override
    @Transactional
    public BookDetailDto update(Long id, BookRequest request) {
        // переконуємось, що товар існує (інакше 404)
        repository.findById(id)
                .orElseThrow(() -> new BookNotFoundException(id));
        Book book = mapper.toDomain(request);
        book.setId(id);                   // зберігаємо той самий id
        Book saved = repository.save(book);
        storeEmbedding(saved);               // перерахувати ембединг під оновлені title/description
        return mapper.toDetail(saved);
    }

    /**
     * Рахує ембединг товару (з title + description) і зберігає у стовпець embedding (pgvector).
     * Текст той самий, що й для FTS, — щоб обидва пошуки спиралися на назву й опис.
     */
    private void storeEmbedding(Book book) {
        String text = (book.getTitle() == null ? "" : book.getTitle()) + " "
                + (book.getDescription() == null ? "" : book.getDescription());
        float[] vector = embeddingService.embed(text);
        repository.updateEmbedding(book.getId(), embeddingService.toVectorLiteral(vector));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        boolean removed = repository.deleteById(id);
        if (!removed) {
            throw new BookNotFoundException(id);
        }
    }
}
