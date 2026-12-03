package com.ua.amazonua.service;

import com.ua.amazonua.domain.Review;
import com.ua.amazonua.exception.BookNotFoundException;
import com.ua.amazonua.repository.BookRepository;
import com.ua.amazonua.repository.mongo.ReviewRepository;
import com.ua.amazonua.web.dto.ReviewDto;
import com.ua.amazonua.web.dto.ReviewRequest;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

/**
 * Реалізація {@link ReviewService} (заняття 2/4).
 *
 * ШАР: service. Працює з ДВОМА сховищами (polyglot persistence):
 *  - {@link ReviewRepository} (MongoDB) — зберігає й читає відгуки-документи;
 *  - {@link BookRepository} (PostgreSQL) — щоб переконатися, що товар існує, перш ніж
 *    додавати до нього відгук. Узгодженість між сховищами тут забезпечує код (а не БД):
 *    у Mongo немає зовнішнього ключа на books.
 *
 * Для MongoDB транзакцій (як у JPA) тут не використовуємо — кожна операція атомарна на рівні
 * одного документа; це типово для документної БД.
 */
@Service
public class ReviewServiceImpl implements ReviewService {

    private final ReviewRepository reviews;
    private final BookRepository books;

    public ReviewServiceImpl(ReviewRepository reviews, BookRepository books) {
        this.reviews = reviews;
        this.books = books;
    }

    @Override
    public List<ReviewDto> findForBook(Long bookId) {
        return reviews.findByBookIdOrderByCreatedAtDesc(bookId).stream()
                .map(ReviewServiceImpl::toDto)
                .toList();
    }

    @Override
    public ReviewDto add(Long bookId, ReviewRequest request) {
        // перевіряємо наявність товару в PostgreSQL — щоб не з'явився відгук на неіснуючий товар
        books.findById(bookId)
                .orElseThrow(() -> new BookNotFoundException(bookId));

        Review review = new Review(null, bookId, request.author(), request.rating(),
                request.text(), Instant.now());
        Review saved = reviews.save(review);   // id генерує MongoDB
        return toDto(saved);
    }

    @Override
    public void delete(String reviewId) {
        reviews.deleteById(reviewId);
    }

    private static ReviewDto toDto(Review r) {
        return new ReviewDto(r.getId(), r.getBookId(), r.getAuthor(),
                r.getRating(), r.getText(), r.getCreatedAt());
    }
}
