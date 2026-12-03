package com.ua.bookforhire;

import com.jayway.jsonpath.JsonPath;
import com.ua.bookforhire.domain.Book;
import com.ua.bookforhire.repository.BookRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Наскрізний тест проти РЕАЛЬНОГО PostgreSQL (Testcontainers):
 * контролер → сервіс → маппер → JPA-адаптер → БД. Нічого не мокається.
 *
 * Тести автономні: перед кожним таблиця очищається (стартові книги з міграцій теж),
 * і кожен тест сам створює свої книги та перевіряє лише їх.
 */
class BookApiIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookRepository repository;

    @BeforeEach
    void clearState() {
        repository.deleteAll();   // чистий старт
    }

    // ---------- хелпери ----------

    private static String bookJson(String title, String genre) {
        return """
                { "title": "%s", "author": "Тестовий автор", "price": 199.00,
                  "year": 2024, "genre": "%s", "coverUrl": "/covers/kobzar.jpg",
                  "description": "Опис" }
                """.formatted(title, genre);
    }

    /** Створює книгу через POST і повертає її реальний id. */
    private long givenBookViaApi(String title, String genre) throws Exception {
        String body = mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson(title, genre)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    /** Швидке створення напряму через доменний репозиторій (для пагінації на багатьох записах). */
    private Book givenBook(String title, String author, String price, int year, String genre) {
        return repository.save(new Book(null, title, author, new BigDecimal(price), year,
                "/covers/kobzar.jpg", "Опис", genre));
    }

    // ---------- CRUD (те саме, що й на Модулі 1 — тепер на Postgres) ----------

    @Test
    void list_returnsExactlyWhatTestCreated() throws Exception {
        givenBookViaApi("Книга A", "Поезія");
        givenBookViaApi("Книга B", "Проза");

        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void createThenGetOne_returnsSavedBook() throws Exception {
        long id = givenBookViaApi("Маруся Чурай", "Поезія");

        mockMvc.perform(get("/api/books/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Маруся Чурай"))
                .andExpect(jsonPath("$.year").value(2024))
                .andExpect(jsonPath("$.genre").value("Поезія"));
    }

    @Test
    void update_replacesBook() throws Exception {
        long id = givenBookViaApi("Стара назва", "Проза");

        mockMvc.perform(put("/api/books/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson("Нова назва", "Драма")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Нова назва"));

        mockMvc.perform(get("/api/books/" + id))
                .andExpect(jsonPath("$.genre").value("Драма"));
    }

    @Test
    void delete_removesBook_thenGetReturns404() throws Exception {
        long id = givenBookViaApi("На видалення", "Проза");

        mockMvc.perform(delete("/api/books/" + id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/books/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void missingBook_returns404ForGetPutDelete() throws Exception {
        mockMvc.perform(get("/api/books/999999"))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/books/999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson("X", "Проза")))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/books/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Книгу з id=999999 не знайдено"));
    }

    @Test
    void create_invalid_returns400AndSavesNothing() throws Exception {
        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"title\": \"\", \"author\": \"Автор\", \"price\": 0, \"genre\": \"Проза\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details", hasSize(2)));

        mockMvc.perform(get("/api/books"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    // ---------- Пагінація і сортування (основна тема 2.3) ----------

    @Test
    void page_splits25BooksIntoPagesOf10() throws Exception {
        for (int i = 1; i <= 25; i++) {
            givenBook("Книга " + i, "Автор", "100.00", 2000, "Проза");
        }

        mockMvc.perform(get("/api/books/page").param("page", "0").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(10)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(25))
                .andExpect(jsonPath("$.totalPages").value(3));

        // остання сторінка — залишок 5
        mockMvc.perform(get("/api/books/page").param("page", "2").param("size", "10"))
                .andExpect(jsonPath("$.content", hasSize(5)))
                .andExpect(jsonPath("$.page").value(2));
    }

    @Test
    void page_sortsByPriceDescAndAsc() throws Exception {
        givenBook("Середня", "Автор", "220.00", 2000, "Проза");
        givenBook("Найдорожча", "Автор", "300.00", 2000, "Проза");
        givenBook("Найдешевша", "Автор", "150.00", 2000, "Проза");

        mockMvc.perform(get("/api/books/page").param("sort", "price,desc"))
                .andExpect(jsonPath("$.content[0].title").value("Найдорожча"))
                .andExpect(jsonPath("$.content[2].title").value("Найдешевша"));

        mockMvc.perform(get("/api/books/page").param("sort", "price,asc"))
                .andExpect(jsonPath("$.content[0].title").value("Найдешевша"));
    }

    @Test
    void page_sortsByYear_mappedToPublishYearColumn() throws Exception {
        givenBook("Стара", "Автор", "100.00", 1840, "Поезія");
        givenBook("Нова", "Автор", "100.00", 2010, "Проза");

        mockMvc.perform(get("/api/books/page").param("sort", "year,desc"))
                .andExpect(jsonPath("$.content[0].title").value("Нова"));
    }

    @Test
    void page_filtersByGenreTogetherWithPagination() throws Exception {
        givenBook("Поезія 1", "Автор", "100.00", 2000, "Поезія");
        givenBook("Поезія 2", "Автор", "110.00", 2000, "Поезія");
        givenBook("Поезія 3", "Автор", "120.00", 2000, "Поезія");
        givenBook("Проза 1", "Автор", "130.00", 2000, "Проза");

        mockMvc.perform(get("/api/books/page")
                        .param("genre", "Поезія").param("size", "2").param("sort", "price,asc"))
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].title").value("Поезія 1"))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void page_unknownSortProperty_returns400() throws Exception {
        givenBook("Книга", "Автор", "100.00", 2000, "Проза");

        mockMvc.perform(get("/api/books/page").param("sort", "nonexistent,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    // ---------- VIEW і збережена функція (оглядово) ----------

    @Test
    void discounted_readsOnlyCheapBooksFromView() throws Exception {
        givenBook("Дешева", "Автор", "150.00", 2000, "Проза");
        givenBook("Дорога", "Автор", "250.00", 2000, "Проза");
        givenBook("Рівно 200", "Автор", "200.00", 2000, "Проза");   // межа: не входить (< 200)

        mockMvc.perform(get("/api/books/discounted"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Дешева"));
    }

    @Test
    void count_callsStoredFunction() throws Exception {
        givenBook("Захар Беркут", "Іван Франко", "200.00", 1883, "Історична проза");
        givenBook("Мойсей", "Іван Франко", "150.00", 1905, "Поезія");
        givenBook("Украдене щастя", "Іван Франко", "130.00", 1893, "Драма");
        givenBook("Кобзар", "Тарас Шевченко", "250.00", 1840, "Поезія");

        mockMvc.perform(get("/api/books/count").param("author", "Іван Франко"))
                .andExpect(status().isOk())
                .andExpect(content().string("3"));
    }

    @Test
    void count_withoutAuthor_returns400() throws Exception {
        mockMvc.perform(get("/api/books/count"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}
