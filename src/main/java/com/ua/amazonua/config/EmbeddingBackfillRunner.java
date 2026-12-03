package com.ua.amazonua.config;

import com.ua.amazonua.domain.Book;
import com.ua.amazonua.repository.BookRepository;
import com.ua.amazonua.service.embedding.EmbeddingService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Первинне заповнення ембедингів при старті застосунку (заняття 2/4).
 *
 * ШАР: config. Товари зі seed-міграцій (002/004/006) не мають ембединга — його рахує
 * застосунок, а не БД. Тому при старті «доіндексовуємо» ті товари, у яких embedding = NULL:
 * рахуємо вектор з title + description і зберігаємо. Нові товари отримують ембединг одразу при
 * створенні (у сервісі), тож цей прохід потрібен лише один раз на свіжій базі.
 *
 * Під профілем in-memory {@code findWithoutEmbedding()} повертає порожньо — прохід не робить
 * нічого.
 */
@Component
public class EmbeddingBackfillRunner implements ApplicationRunner {

    private final BookRepository repository;
    private final EmbeddingService embeddingService;

    public EmbeddingBackfillRunner(BookRepository repository, EmbeddingService embeddingService) {
        this.repository = repository;
        this.embeddingService = embeddingService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<Book> missing = repository.findWithoutEmbedding();
        for (Book p : missing) {
            String text = (p.getTitle() == null ? "" : p.getTitle()) + " "
                    + (p.getDescription() == null ? "" : p.getDescription());
            String vector = embeddingService.toVectorLiteral(embeddingService.embed(text));
            repository.updateEmbedding(p.getId(), vector);
        }
    }
}
