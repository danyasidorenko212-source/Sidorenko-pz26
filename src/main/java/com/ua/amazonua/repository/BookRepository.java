package com.ua.amazonua.repository;

import com.ua.amazonua.domain.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Контракт сховища товарів (ПОРТ).
 *
 * ШАР: repository (абстракція). Сервіс залежить САМЕ від цього інтерфейсу,
 * а не від конкретної реалізації — це DIP (Dependency Inversion).
 *
 * Заняття 1/2: реалізація — {@link InMemoryBookRepository}; додано методи
 * видалення та пошуку за категорією (для повного CRUD і фільтра).
 * Крок 2: з'явиться JPA-реалізація; сервіс і контролер не зміняться.
 */
public interface BookRepository {

    List<Book> findAll();

    List<Book> findByGenre(String genre);

    /**
     * Комбінований фільтр/пошук для панелі фільтрів UI: категорія + діапазон ціни +
     * текстовий пошук (усі критерії опційні, null = не застосовувати).
     * Текстовий пошук примітивний (LIKE по title) — його обмеження є навчальним акцентом 2/1.
     */
    List<Book> search(String genre, BigDecimal minPrice, BigDecimal maxPrice, String q);

    /**
     * Заняття 2/2: ПАГІНОВАНИЙ варіант {@link #search}. Ті самі опційні критерії, але
     * повертає ОДНУ сторінку результатів ({@link Page}) згідно з {@link Pageable}
     * (номер і розмір сторінки + сортування). Потрібен для великих переліків, щоб не
     * вантажити всі записи одразу.
     */
    Page<Book> searchPage(String genre, BigDecimal minPrice, BigDecimal maxPrice, String q, Pageable pageable);

    /**
     * Заняття 2/4: ПОВНОТЕКСТОВИЙ пошук (FTS) по назві й опису, відсортований за
     * релевантністю. На відміну від примітивного LIKE ({@link #search}), це пошук за
     * нормалізованим текстом із ранжуванням — реалізується засобами PostgreSQL (tsvector).
     */
    List<Book> searchFullText(String q);

    /**
     * Заняття 2/4: ВЕКТОРНИЙ пошук (pgvector) — найближчі товари за змістом до заданого
     * вектора. vectorLiteral — рядок формату "[0.1,-0.3,...]" (ембединг запиту). Повертає
     * товари у порядку зростання відстані (спершу найсхожіші), лише ті, що ближче за
     * maxDistance (поріг відсікає зовсім несхожі), і не більше limit.
     */
    List<Book> searchByVector(String vectorLiteral, double maxDistance, int limit);

    /**
     * Заняття 2/4: зберегти ембединг товару (стовпець embedding типу vector).
     * vectorLiteral — "[...]"; викликається після збереження товару.
     */
    void updateEmbedding(Long id, String vectorLiteral);

    /** Заняття 2/4: товари без ембединга — для первинного заповнення при старті. */
    List<Book> findWithoutEmbedding();

    /** Унікальні категорії (для випадаючого списку фільтра на UI). */
    List<String> findCategories();

    /**
     * Заняття 2/2 (ОГЛЯДОВО): рядки SQL-view books_discounted (id, title, price, image_url).
     * View — збережений іменований запит у БД; читаємо його як таблицю.
     */
    List<DiscountedRow> findDiscounted();

    /** Заняття 2/2: ПАГІНОВАНЕ читання view «товари зі знижкою». */
    Page<DiscountedRow> findDiscountedPage(Pageable pageable);

    /**
     * Заняття 2/2 (ОГЛЯДОВО): результат збереженої функції count_books_by_genre.
     * Повертає кількість товарів у вказаній категорії, пораховану кодом у самій БД.
     */
    long countByGenreFunction(String genre);

    /** Рядок view «товари зі знижкою» (зріз для демонстрації VIEW + фото для картки). */
    record DiscountedRow(Long id, String title, BigDecimal price, String imageUrl) {
    }

    Optional<Book> findById(Long id);

    Book save(Book book);

    boolean deleteById(Long id);

    /**
     * Видалити ВСІ записи зі сховища.
     * Потрібно для ізоляції інтеграційних тестів: кожен тест має стартувати з
     * відомого стану, щоб тести не впливали один на одного. У Модулі 2 (реальна БД)
     * цей метод надасть {@code JpaRepository.deleteAll()}.
     */
    void deleteAll();
}
