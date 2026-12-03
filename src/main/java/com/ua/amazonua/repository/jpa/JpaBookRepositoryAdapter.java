package com.ua.amazonua.repository.jpa;

import com.ua.amazonua.domain.Book;
import com.ua.amazonua.repository.BookRepository;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Реалізація доменного {@link BookRepository} поверх Spring Data JPA.
 *
 * ШАР: repository/jpa. Це адаптер: він реалізує НАШ інтерфейс сховища, делегуючи
 * виклики до {@link BookJpaRepository}. Завдяки цьому сервіс і контролер
 * залежать від того самого {@code BookRepository}, що й раніше, і НЕ зміняться
 * при переході з пам'яті на БД — наочна інверсія залежностей (DIP).
 *
 * {@code @Primary} робить цю реалізацію основною (замість in-memory, яка лишилась
 * у коді лише для демонстрації/тестів під профілем).
 */
@Repository
@Primary
public class JpaBookRepositoryAdapter implements BookRepository {

    private final BookJpaRepository jpa;

    public JpaBookRepositoryAdapter(BookJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public List<Book> findAll() {
        return jpa.findAll();
    }

    @Override
    public List<Book> findByGenre(String genre) {
        return jpa.findByGenreIgnoreCase(genre);
    }

    @Override
    public List<Book> search(String genre, BigDecimal minPrice, BigDecimal maxPrice, String q) {
        // усі текстові критерії — через LIKE-патерни у нижньому регістрі (wildcards %…%);
        // null лишається null, тож відповідна умова не застосовується
        String genrePattern = likePattern(genre);
        String qPattern = likePattern(q);
        return jpa.search(genrePattern, minPrice, maxPrice, qPattern);
    }

    @Override
    public Page<Book> searchPage(String genre, BigDecimal minPrice, BigDecimal maxPrice,
                                    String q, Pageable pageable) {
        // ті самі LIKE-патерни, що й у search(); сторінку й сортування несе Pageable
        return jpa.searchPage(likePattern(genre), minPrice, maxPrice, likePattern(q), pageable);
    }

    @Override
    public List<Book> searchFullText(String q) {
        // делегуємо в нативний FTS-запит Spring Data; патерни тут не потрібні — tsquery сам нормалізує
        return jpa.searchFullText(q);
    }

    @Override
    public List<Book> searchByVector(String vectorLiteral, double maxDistance, int limit) {
        return jpa.searchByVector(vectorLiteral, maxDistance, limit);
    }

    @Override
    public void updateEmbedding(Long id, String vectorLiteral) {
        jpa.updateEmbedding(id, vectorLiteral);
    }

    @Override
    public List<Book> findWithoutEmbedding() {
        return jpa.findWithoutEmbedding();
    }

    @Override
    public List<String> findCategories() {
        return jpa.findDistinctCategories();
    }

    @Override
    public List<DiscountedRow> findDiscounted() {
        // кожен рядок view приходить як Object[] {id, title, price, image_url}; мапимо у record
        return jpa.findDiscountedView().stream()
                .map(JpaBookRepositoryAdapter::toDiscountedRow)
                .toList();
    }

    @Override
    public Page<DiscountedRow> findDiscountedPage(Pageable pageable) {
        // Page<Object[]> → Page<DiscountedRow> (map зберігає метадані сторінки)
        return jpa.findDiscountedViewPage(pageable).map(JpaBookRepositoryAdapter::toDiscountedRow);
    }

    private static DiscountedRow toDiscountedRow(Object[] r) {
        return new DiscountedRow(
                ((Number) r[0]).longValue(),
                (String) r[1],
                (BigDecimal) r[2],
                (String) r[3]);
    }

    @Override
    public long countByGenreFunction(String genre) {
        return jpa.countByGenreFunction(genre);
    }

    private static String likePattern(String value) {
        return value == null ? null : "%" + value.toLowerCase() + "%";
    }

    @Override
    public Optional<Book> findById(Long id) {
        return jpa.findById(id);
    }

    @Override
    public Book save(Book book) {
        return jpa.save(book);
    }

    @Override
    public boolean deleteById(Long id) {
        if (jpa.existsById(id)) {
            jpa.deleteById(id);
            return true;
        }
        return false;
    }

    @Override
    public void deleteAll() {
        jpa.deleteAll();
    }
}
