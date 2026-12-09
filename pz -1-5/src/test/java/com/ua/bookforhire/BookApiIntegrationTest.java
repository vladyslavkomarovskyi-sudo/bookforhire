package com.ua.bookforhire;

import com.jayway.jsonpath.JsonPath;
import com.ua.bookforhire.repository.BookRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Наскрізний тест: піднімається весь застосунок, нічого не мокається.
 * Запит проходить контролер → сервіс → маппер → репозиторій.
 *
 * Тести автономні: перед кожним сховище очищається, і кожен тест сам створює
 * свої книги через API (не покладається на сидер і на конкретні id).
 */
@SpringBootTest
@AutoConfigureMockMvc
class BookApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookRepository repository;

    @BeforeEach
    void clearState() {
        repository.deleteAll();   // чистий старт
    }

    private static String bookJson(String title, String genre) {
        return """
                { "title": "%s", "author": "Тестовий автор", "price": 199.00,
                  "year": 2024, "genre": "%s", "coverUrl": "/covers/kobzar.jpg",
                  "description": "Опис" }
                """.formatted(title, genre);
    }

    /** Створює книгу через POST і повертає її реальний id. */
    private long givenBook(String title, String genre) throws Exception {
        String body = mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson(title, genre)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void list_returnsExactlyWhatTestCreated() throws Exception {
        givenBook("Книга A", "Поезія");
        givenBook("Книга B", "Проза");

        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void list_filtersByGenreIgnoringCase() throws Exception {
        givenBook("Книга A", "Поезія");
        givenBook("Книга B", "Проза");
        givenBook("Книга C", "Проза");

        mockMvc.perform(get("/api/books").param("genre", "проза"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void createThenGetOne_returnsSavedBook() throws Exception {
        long id = givenBook("Маруся Чурай", "Поезія");

        mockMvc.perform(get("/api/books/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Маруся Чурай"))
                .andExpect(jsonPath("$.genre").value("Поезія"));
    }

    @Test
    void update_replacesBook() throws Exception {
        long id = givenBook("Стара назва", "Проза");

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
        long id = givenBook("На видалення", "Проза");

        mockMvc.perform(delete("/api/books/" + id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/books/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void missingBook_returns404ForGetPutDelete() throws Exception {
        mockMvc.perform(get("/api/books/999"))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/books/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson("X", "Проза")))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/books/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Книгу з id=999 не знайдено"));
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
}
