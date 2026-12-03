package com.ua.amazonua.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ua.amazonua.AbstractIntegrationTest;
import com.ua.amazonua.repository.BookRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * END-TO-END інтеграційний тест: піднімає ВЕСЬ застосунок (@SpringBootTest) з РЕАЛЬНИМИ
 * бінами — контролер, сервіс, маппер, репозиторій. Нічого не мокаємо.
 *
 * АВТОНОМІЯ ТЕСТІВ: перед кожним тестом сховище ПОВНІСТЮ очищається (deleteAll), тому
 * кожен тест стартує з ПОРОЖНЬОГО стану і САМ готує рівно ті дані, які йому потрібні
 * (через приватний хелпер {@link #givenBook}). Тест не покладається на глобальний
 * BookSeeder і не "знає" про чужі дані — звідси повна незалежність від інших тестів
 * і від вмісту сіду застосунку.
 *
 * (BookSeeder лишається для ЗАПУСКУ застосунку — щоб магазин не був порожнім, — але
 * у тестах НЕ використовується.)
 *
 * Заняття 2/1: тест іде проти РЕАЛЬНОГО PostgreSQL у контейнері. Контейнер — спільний
 * singleton із {@link AbstractIntegrationTest} (один на весь прогін). Контролер і сервіс
 * НЕ змінилися порівняно з in-memory — наочна інверсія залежностей (DIP): змінилась лише
 * реалізація репозиторію. Slice-тест (@WebMvcTest) базу не покриває, тому лишається окремо.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BookApiIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BookRepository repository;

    /** Порожній старт: кожен тест далі сам створює потрібні йому дані. */
    @BeforeEach
    void clearState() {
        repository.deleteAll();
    }

    // --- Фабрика тестових даних: тест створює товар через API й отримує його реальний id. ---

    private long givenBook(String title, String genre) throws Exception {
        return givenBook(title, genre, new BigDecimal("100.00"));
    }

    private long givenBook(String title, String genre, BigDecimal price) throws Exception {
        BookRequest request = new BookRequest(
                title, price, "/images/mouse.svg",
                List.of("/images/mouse.svg"), "опис", genre,
                List.of(new CharacteristicDto("Ключ", "Значення")));
        String body = mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    @Test
    void getAll_returnsExactlyWhatTestCreated() throws Exception {
        // тест САМ створює рівно 2 товари — і перевіряє рівно 2 (не прив'язано до сіду)
        givenBook("Товар A", "Категорія1");
        givenBook("Товар B", "Категорія2");

        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void filter_byGenrePriceAndSearch_throughRealDb() throws Exception {
        // тест сам готує набір даних із різними категоріями/цінами/назвами
        givenBook("Навушники AudioPro", "Аудіо", new BigDecimal("1299.00"));
        givenBook("Клавіатура MechKey", "Периферія", new BigDecimal("1890.00"));
        givenBook("Миша GlideMouse", "Периферія", new BigDecimal("749.00"));

        // фільтр за категорією (точна назва)
        mockMvc.perform(get("/api/books").param("genre", "Периферія"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // фільтр за категорією ЧАСТКОВО (wildcard %пери%) — теж знаходить "Периферія"
        mockMvc.perform(get("/api/books").param("genre", "пери"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // діапазон ціни (1000..2000) → лишаються навушники і клавіатура
        mockMvc.perform(get("/api/books").param("minPrice", "1000").param("maxPrice", "2000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // текстовий пошук LIKE за назвою
        mockMvc.perform(get("/api/books").param("q", "миша"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Миша GlideMouse"));

        // комбінація: категорія + пошук
        mockMvc.perform(get("/api/books").param("genre", "Периферія").param("q", "клав"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Клавіатура MechKey"));
    }

    @Test
    void search_like_isSubstringOnly_notSmart() throws Exception {
        // ДЕМОНСТРАЦІЯ межі LIKE: він шукає ЛИШЕ підрядок буква-в-букву.
        givenBook("Навушники бездротові", "Аудіо");

        // точний підрядок — знайдено
        mockMvc.perform(get("/api/books").param("q", "бездрот"))
                .andExpect(jsonPath("$.length()").value(1));

        // друкарська помилка ("наушники") — LIKE НЕ знаходить (немає розуміння словоформ/помилок)
        mockMvc.perform(get("/api/books").param("q", "наушники"))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void fullTextSearch_matchesByWordAndRanks() throws Exception {
        // FTS шукає за СЛОВАМИ (нормалізований текст), а не підрядком, і ранжує за релевантністю
        givenBook("Навушники бездротові", "Аудіо");
        givenBook("Клавіатура ігрова", "Периферія");

        // слово з назви — знайдено (пошук по search_vector, не LIKE)
        mockMvc.perform(get("/api/books/search").param("q", "бездротові"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Навушники бездротові"));

        // кілька слів у запиті (plainto_tsquery ставить AND) — знаходить лише той товар,
        // де є обидва слова
        mockMvc.perform(get("/api/books/search").param("q", "навушники бездротові"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // слова з іншого товару у FTS — знайдено саме його
        mockMvc.perform(get("/api/books/search").param("q", "клавіатура"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Клавіатура ігрова"));
    }

    @Test
    void vectorSearch_returnsNearestAndFiltersFarOnes() throws Exception {
        // Векторний режим (pgvector): embedding рахується при створенні товару.
        // Навчальний ембединг детермінований: тексти зі СПІЛЬНИМИ словами ближчі.
        givenBook("Навушники бездротові преміум", "Аудіо");   // спільні слова із запитом → близько
        givenBook("Монітор великий", "Монітори");             // жодного спільного слова → далеко

        // запит зі словами першого товару → він у результаті; далекий «Монітор» відсікає поріг
        mockMvc.perform(get("/api/books/search")
                        .param("q", "навушники бездротові")
                        .param("mode", "vector"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Навушники бездротові преміум"))
                // поріг відсікає зовсім несхоже — монітора в результаті немає
                .andExpect(jsonPath("$[?(@.name == 'Монітор великий')]").isEmpty());
    }

    @Test
    void getAll_whenEmpty_returnsEmptyList() throws Exception {
        // нічого не створюємо — старт порожній, тож перелік порожній
        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void getById_returnsBookWithDetails() throws Exception {
        long id = givenBook("Навушники", "Аудіо"); // тест сам створив свій товар

        mockMvc.perform(get("/api/books/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value((int) id))
                .andExpect(jsonPath("$.title").value("Навушники"))
                .andExpect(jsonPath("$.genre").value("Аудіо"))   // категорія тепер у деталях (для редагування в UI)
                .andExpect(jsonPath("$.characteristics").isArray())
                .andExpect(jsonPath("$.images").isArray());
    }

    @Test
    void categories_returnsDistinctSorted() throws Exception {
        givenBook("A", "Периферія");
        givenBook("B", "Аудіо");
        givenBook("C", "Периферія");   // дубль категорії

        mockMvc.perform(get("/api/books/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))          // унікальні
                .andExpect(jsonPath("$[0]").value("Аудіо"))          // відсортовано
                .andExpect(jsonPath("$[1]").value("Периферія"));
    }

    @Test
    void getById_missing_returns404WithErrorBody() throws Exception {
        // нічого не створюємо — будь-який id відсутній; проходить крізь реальний GlobalExceptionHandler
        mockMvc.perform(get("/api/books/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"));
    }

    @Test
    void createThenReadThenDelete_fullCycleThroughAllLayers() throws Exception {
        long id = givenBook("Коврик для миші", "Аксесуари");

        // READ створеного — справді збережений
        mockMvc.perform(get("/api/books/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Коврик для миші"));

        // DELETE → 204, і потім 404 (реально видалено)
        mockMvc.perform(delete("/api/books/" + id))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/books/" + id))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_invalid_returns400ThroughRealValidation() throws Exception {
        String invalidJson = """
                { "title": "", "price": -5, "genre": "" }
                """;

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details").isArray());
    }

    // --- Заняття 2/2: пагінація і сортування (крізь контролер → сервіс → реальний репозиторій) ---

    @Test
    void page_returnsRequestedSliceAndTotals() throws Exception {
        // тест сам створює рівно 5 товарів однієї категорії
        for (int i = 1; i <= 5; i++) {
            givenBook("Товар " + i, "Гаджети", new BigDecimal(i * 100));
        }

        // друга сторінка по 2 елементи (page=1, size=2) → лишається 2 елементи, усього 5/3 сторінки
        mockMvc.perform(get("/api/books/page")
                        .param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));
    }

    @Test
    void page_sortByPriceDesc_ordersAcrossRealDb() throws Exception {
        givenBook("Дешевий", "Гаджети", new BigDecimal("100.00"));
        givenBook("Дорогий", "Гаджети", new BigDecimal("900.00"));
        givenBook("Середній", "Гаджети", new BigDecimal("500.00"));

        // сортування задає Pageable через ?sort=price,desc — найдорожчий має бути першим
        mockMvc.perform(get("/api/books/page").param("sort", "price,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Дорогий"))
                .andExpect(jsonPath("$.content[2].title").value("Дешевий"));
    }

    @Test
    void page_appliesFilterTogetherWithPaging() throws Exception {
        givenBook("Навушники", "Аудіо", new BigDecimal("1200.00"));
        givenBook("Клавіатура", "Периферія", new BigDecimal("1800.00"));
        givenBook("Миша", "Периферія", new BigDecimal("700.00"));

        // фільтр за категорією + пагінація разом
        mockMvc.perform(get("/api/books/page")
                        .param("genre", "Периферія").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    // --- Заняття 2/2 (оглядово): VIEW і збережена функція на реальному PostgreSQL ---

    @Test
    void discountedView_returnsBooksBelowThreshold() throws Exception {
        // view books_discounted: price < 1500
        givenBook("Дешева миша", "Периферія", new BigDecimal("749.00"));
        givenBook("Дорогий монітор", "Монітори", new BigDecimal("8499.00"));

        mockMvc.perform(get("/api/books/discounted"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Дешева миша"))
                .andExpect(jsonPath("$[0].imageUrl").value("/images/mouse.svg"));
    }

    @Test
    void discountedPage_paginatesView() throws Exception {
        // 4 дешевих (< 1500) + 1 дорогий → у поданні 4
        for (int i = 1; i <= 4; i++) {
            givenBook("Акція " + i, "Акції", new BigDecimal(i * 100));
        }
        givenBook("Дорогий", "Монітори", new BigDecimal("9999.00"));

        mockMvc.perform(get("/api/books/discounted/page").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void countFunction_returnsCountForGenre() throws Exception {
        // збережена функція count_books_by_genre рахує в самій БД
        givenBook("A", "Периферія");
        givenBook("B", "Периферія");
        givenBook("C", "Аудіо");

        mockMvc.perform(get("/api/books/count").param("genre", "Периферія"))
                .andExpect(status().isOk())
                .andExpect(content().string("2"));
    }
}
