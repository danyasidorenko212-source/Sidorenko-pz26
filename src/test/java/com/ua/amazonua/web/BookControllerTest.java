package com.ua.amazonua.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ua.amazonua.exception.BookNotFoundException;
import com.ua.amazonua.service.BookService;
import com.ua.amazonua.web.dto.CharacteristicDto;
import com.ua.amazonua.web.dto.PageDto;
import com.ua.amazonua.web.dto.BookCardDto;
import com.ua.amazonua.web.dto.BookDetailDto;
import com.ua.amazonua.web.dto.BookRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * INTEGRATION-тест веб-шару: піднімаємо лише контролер (@WebMvcTest),
 * сервіс (інтерфейс) замокано. Перевіряємо HTTP-статуси й JSON.
 */
@WebMvcTest(BookController.class)
class BookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private BookService bookService;

    private BookDetailDto sampleDetail() {
        return new BookDetailDto(1L, "Навушники", new BigDecimal("1299.00"), "/images/h.svg",
                List.of("/images/h.svg", "/images/h2.svg"), "Опис товару", "Аудіо",
                List.of(new CharacteristicDto("Колір", "Чорний")));
    }

    private BookRequest sampleRequest() {
        return new BookRequest("Навушники", new BigDecimal("1299.00"), "/images/h.svg",
                List.of("/images/h.svg"), "Опис", "Аудіо", List.of());
    }

    @Test
    void list_returnsBookCards() throws Exception {
        when(bookService.search(null, null, null, null)).thenReturn(List.of(
                new BookCardDto(1L, "Навушники", new BigDecimal("1299.00"), "/images/h.svg")
        ));

        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].title").value("Навушники"));
    }

    @Test
    void page_returnsPageDtoWithContentAndMetadata() throws Exception {
        // сервіс замокано: перевіряємо, що контролер віддає структуру PageDto в JSON
        PageDto<BookCardDto> page = new PageDto<>(
                List.of(new BookCardDto(1L, "Навушники", new BigDecimal("1299.00"), "/images/h.svg")),
                0, 20, 1, 1);
        when(bookService.searchPage(eq(null), eq(null), eq(null), eq(null), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/books/page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Навушники"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void list_withGenre_passesFilter() throws Exception {
        when(bookService.search("Аудіо", null, null, null)).thenReturn(List.of(
                new BookCardDto(1L, "Навушники", new BigDecimal("1299.00"), "/images/h.svg")
        ));

        mockMvc.perform(get("/api/books").param("genre", "Аудіо"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Навушники"));
        verify(bookService).search("Аудіо", null, null, null);
    }

    @Test
    void list_withPriceAndQuery_passesAllFilters() throws Exception {
        when(bookService.search(null, new BigDecimal("500"), new BigDecimal("2000"), "нав"))
                .thenReturn(List.of(
                        new BookCardDto(1L, "Навушники", new BigDecimal("1299.00"), "/images/h.svg")));

        mockMvc.perform(get("/api/books")
                        .param("minPrice", "500")
                        .param("maxPrice", "2000")
                        .param("q", "нав"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Навушники"));
        verify(bookService).search(null, new BigDecimal("500"), new BigDecimal("2000"), "нав");
    }

    @Test
    void getOne_returnsBookDetail() throws Exception {
        when(bookService.findById(1L)).thenReturn(sampleDetail());

        mockMvc.perform(get("/api/books/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.images.length()").value(2))
                .andExpect(jsonPath("$.characteristics[0].title").value("Колір"));
    }

    @Test
    void getOne_returns404WithErrorBody() throws Exception {
        when(bookService.findById(999L)).thenThrow(new BookNotFoundException(999L));

        // Заняття 1/4: 404 тепер формує GlobalExceptionHandler — зі структурованим тілом ErrorResponse.
        mockMvc.perform(get("/api/books/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Товар з id=999 не знайдено"));
    }

    @Test
    void create_returns400WhenInvalid() throws Exception {
        // порожня назва + від'ємна ціна → @Valid не проходить → 400 з переліком проблем
        String invalidJson = """
                { "title": "", "price": -5, "genre": "" }
                """;

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.details").isArray())
                .andExpect(jsonPath("$.details.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)));
    }

    @Test
    void create_returns201() throws Exception {
        when(bookService.create(any(BookRequest.class))).thenReturn(sampleDetail());

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void update_returns200() throws Exception {
        when(bookService.update(eq(1L), any(BookRequest.class))).thenReturn(sampleDetail());

        mockMvc.perform(put("/api/books/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleRequest())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void update_returns404WhenMissing() throws Exception {
        when(bookService.update(eq(999L), any(BookRequest.class)))
                .thenThrow(new BookNotFoundException(999L));

        mockMvc.perform(put("/api/books/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleRequest())))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_returns204() throws Exception {
        mockMvc.perform(delete("/api/books/1"))
                .andExpect(status().isNoContent());
        verify(bookService).delete(1L);
    }

    @Test
    void delete_returns404WhenMissing() throws Exception {
        doThrow(new BookNotFoundException(999L)).when(bookService).delete(999L);

        mockMvc.perform(delete("/api/books/999"))
                .andExpect(status().isNotFound());
    }
}
