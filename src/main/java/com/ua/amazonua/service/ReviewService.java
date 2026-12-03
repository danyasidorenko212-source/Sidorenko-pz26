package com.ua.amazonua.service;

import com.ua.amazonua.web.dto.ReviewDto;
import com.ua.amazonua.web.dto.ReviewRequest;

import java.util.List;

/**
 * Контракт сервісу відгуків (заняття 2/4).
 *
 * ШАР: service (абстракція). Контролер залежить від цього інтерфейсу — DIP.
 */
public interface ReviewService {

    /** Відгуки товару, найновіші спершу. */
    List<ReviewDto> findForBook(Long bookId);

    /** Додати відгук до товару; кидає BookNotFoundException, якщо товару немає. */
    ReviewDto add(Long bookId, ReviewRequest request);

    /** Видалити документ відгуку за його MongoDB id. */
    void delete(String reviewId);
}
