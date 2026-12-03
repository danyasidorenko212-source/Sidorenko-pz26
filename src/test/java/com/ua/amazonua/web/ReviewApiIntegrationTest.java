package com.ua.amazonua.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ua.amazonua.AbstractIntegrationTest;
import com.ua.amazonua.repository.BookRepository;
import com.ua.amazonua.repository.mongo.ReviewRepository;
import com.ua.amazonua.web.dto.CharacteristicDto;
import com.ua.amazonua.web.dto.BookRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * END-TO-END тест відгуків (заняття 2/4): весь застосунок із РЕАЛЬНИМИ PostgreSQL і MongoDB
 * (singleton-контейнери з {@link AbstractIntegrationTest}). Нічого не мокано.
 *
 * АВТОНОМІЯ: перед кожним тестом чистимо ОБИДВА сховища (товари в Postgres і відгуки в Mongo),
 * кожен тест сам створює потрібні дані.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ReviewApiIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BookRepository books;

    @Autowired
    private ReviewRepository reviews;

    @BeforeEach
    void clear() {
        books.deleteAll();   // PostgreSQL
        reviews.deleteAll();    // MongoDB
    }

    private long givenBook() throws Exception {
        BookRequest request = new BookRequest(
                "Навушники", new BigDecimal("1299.00"), "/images/headphones.svg",
                List.of("/images/headphones.svg"), "опис", "Аудіо",
                List.of(new CharacteristicDto("Колір", "Чорний")));
        String body = mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private void addReview(long bookId, String author, int rating, String text) throws Exception {
        String json = """
                { "author": "%s", "rating": %d, "text": "%s" }
                """.formatted(author, rating, text);
        mockMvc.perform(post("/api/books/" + bookId + "/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated());
    }

    @Test
    void addAndListReviews_throughMongo() throws Exception {
        long id = givenBook();

        addReview(id, "Олена", 5, "Чудові навушники!");
        addReview(id, "Ігор", 4, "Добрий звук, але довго заряджаються.");

        mockMvc.perform(get("/api/books/" + id + "/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                // найновіші спершу → останній доданий ("Ігор") на першому місці
                .andExpect(jsonPath("$[0].author").value("Ігор"))
                .andExpect(jsonPath("$[0].rating").value(4))
                .andExpect(jsonPath("$[1].author").value("Олена"));
    }

    @Test
    void addReview_toMissingBook_returns404() throws Exception {
        String json = """
                { "author": "Хтось", "rating": 5, "text": "..." }
                """;
        mockMvc.perform(post("/api/books/999999/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isNotFound());
    }

    @Test
    void addReview_invalidRating_returns400() throws Exception {
        long id = givenBook();
        String json = """
                { "author": "", "rating": 9, "text": "" }
                """;
        mockMvc.perform(post("/api/books/" + id + "/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reviews_areIsolatedPerBook() throws Exception {
        long a = givenBook();
        long b = givenBook();
        addReview(a, "Автор A", 5, "відгук A");

        mockMvc.perform(get("/api/books/" + b + "/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
