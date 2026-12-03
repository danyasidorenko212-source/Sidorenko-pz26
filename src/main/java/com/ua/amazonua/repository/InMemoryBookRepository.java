package com.ua.amazonua.repository;

import com.ua.amazonua.domain.Book;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory реалізація {@link BookRepository} (використовувалась на заняттях 1/1–1/5).
 *
 * ШАР: repository. Заняття 2/1: основною стала JPA-реалізація
 * ({@code JpaBookRepositoryAdapter}). Цю лишено для демонстрації інверсії залежностей —
 * активується ЛИШЕ під профілем {@code inmemory} (щоб не конфліктувати з JPA-реалізацією).
 * Увімкнути: {@code --spring.profiles.active=inmemory}. Наочно показує: щоб замінити
 * сховище, достатньо підставити іншу реалізацію ТОГО САМОГО інтерфейсу — сервіс/контролер
 * не зміняться.
 */
@Repository
@Profile("inmemory")
public class InMemoryBookRepository implements BookRepository {

    private final Map<Long, Book> storage = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public List<Book> findAll() {
        return new ArrayList<>(storage.values());
    }

    @Override
    public List<Book> findByGenre(String genre) {
        return storage.values().stream()
                .filter(p -> genre.equalsIgnoreCase(p.getGenre()))
                .toList();
    }

    @Override
    public List<Book> search(String genre, java.math.BigDecimal minPrice,
                                java.math.BigDecimal maxPrice, String q) {
        // той самий примітив, що й SQL LIKE %…%: підрядок без урахування регістру
        String catLower = genre == null ? null : genre.toLowerCase();
        String qLower = q == null ? null : q.toLowerCase();
        return storage.values().stream()
                .filter(p -> catLower == null ||
                        (p.getGenre() != null && p.getGenre().toLowerCase().contains(catLower)))
                .filter(p -> minPrice == null || p.getPrice().compareTo(minPrice) >= 0)
                .filter(p -> maxPrice == null || p.getPrice().compareTo(maxPrice) <= 0)
                .filter(p -> qLower == null || p.getTitle().toLowerCase().contains(qLower))
                .sorted(java.util.Comparator.comparing(Book::getId))
                .toList();
    }

    @Override
    public Page<Book> searchPage(String genre, java.math.BigDecimal minPrice,
                                    java.math.BigDecimal maxPrice, String q, Pageable pageable) {
        // застосовуємо ті самі фільтри, тоді вручну «вирізаємо» потрібну сторінку
        List<Book> all = search(genre, minPrice, maxPrice, q);
        int from = (int) Math.min(pageable.getOffset(), all.size());
        int to = Math.min(from + pageable.getPageSize(), all.size());
        List<Book> pageContent = all.subList(from, to);
        // загальна кількість (all.size()) потрібна для totalElements/totalPages у Page
        return new PageImpl<>(pageContent, pageable, all.size());
    }

    @Override
    public List<Book> searchFullText(String q) {
        // Справжній FTS (tsvector) є лише в PostgreSQL. У пам'яті даємо спрощений замінник —
        // підрядок по назві/опису — щоб ендпоінт працював і під профілем inmemory.
        String needle = q == null ? "" : q.toLowerCase();
        return storage.values().stream()
                .filter(p -> (p.getTitle() != null && p.getTitle().toLowerCase().contains(needle))
                        || (p.getDescription() != null && p.getDescription().toLowerCase().contains(needle)))
                .sorted(java.util.Comparator.comparing(Book::getId))
                .toList();
    }

    @Override
    public List<Book> searchByVector(String vectorLiteral, double maxDistance, int limit) {
        // Векторний пошук (pgvector) працює лише на PostgreSQL. У пам'яті — порожньо.
        return List.of();
    }

    @Override
    public void updateEmbedding(Long id, String vectorLiteral) {
        // у пам'яті ембединги не зберігаємо — no-op
    }

    @Override
    public List<Book> findWithoutEmbedding() {
        return List.of();   // у пам'яті ембедингів немає
    }

    @Override
    public List<String> findCategories() {
        return storage.values().stream()
                .map(Book::getGenre)
                .filter(c -> c != null)
                .distinct()
                .sorted()
                .toList();
    }

    @Override
    public List<DiscountedRow> findDiscounted() {
        // VIEW існує лише в PostgreSQL; у пам'яті подань немає
        throw new UnsupportedOperationException(
                "SQL-view books_discounted доступний лише на PostgreSQL, не в in-memory сховищі");
    }

    @Override
    public Page<DiscountedRow> findDiscountedPage(Pageable pageable) {
        throw new UnsupportedOperationException(
                "SQL-view books_discounted доступний лише на PostgreSQL, не в in-memory сховищі");
    }

    @Override
    public long countByGenreFunction(String genre) {
        // збережена функція існує лише в PostgreSQL
        throw new UnsupportedOperationException(
                "Збережена функція count_books_by_genre доступна лише на PostgreSQL");
    }

    @Override
    public Optional<Book> findById(Long id) {
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public Book save(Book book) {
        if (book.getId() == null) {
            book.setId(sequence.incrementAndGet());
        }
        storage.put(book.getId(), book);
        return book;
    }

    @Override
    public boolean deleteById(Long id) {
        return storage.remove(id) != null;
    }

    @Override
    public void deleteAll() {
        storage.clear();
        sequence.set(0); // скидаємо лічильник, щоб id після повторного seed були передбачувані (1, 2, ...)
    }
}
