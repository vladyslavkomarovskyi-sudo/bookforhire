package com.ua.bookforhire.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Перевірка всіх шести операцій CRUD і валідації вхідних даних.
 * Кожен тест отримує свіжий контекст (і свіжі 5 книг із сидера).
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class BookControllerTest {

    private static final String BOOK_JSON = """
            {
              "title": "Маруся Чурай",
              "author": "Ліна Костенко",
              "price": 230.00,
              "year": 1979,
              "genre": "Поезія",
              "coverUrl": "/covers/kobzar.jpg",
              "description": "Історичний роман у віршах."
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void listReturnsAllSeededBooks() throws Exception {
        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)));
    }

    @Test
    void listFiltersByGenre() throws Exception {
        mockMvc.perform(get("/api/books").param("genre", "Проза"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].id", everyItem(notNullValue())));
    }

    @Test
    void getOneReturnsDetails() throws Exception {
        mockMvc.perform(get("/api/books/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Кобзар"))
                .andExpect(jsonPath("$.genre").value("Поезія"));
    }

    @Test
    void getOneUnknownIdReturns404() throws Exception {
        mockMvc.perform(get("/api/books/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void createReturns201WithNewId() throws Exception {
        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BOOK_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(6))
                .andExpect(jsonPath("$.title").value("Маруся Чурай"));

        mockMvc.perform(get("/api/books"))
                .andExpect(jsonPath("$", hasSize(6)));
    }

    @Test
    void updateReturns200AndReplacesBook() throws Exception {
        mockMvc.perform(put("/api/books/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BOOK_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.author").value("Ліна Костенко"));
    }

    @Test
    void updateUnknownIdReturns404() throws Exception {
        mockMvc.perform(put("/api/books/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BOOK_JSON))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteReturns204AndRemovesBook() throws Exception {
        mockMvc.perform(delete("/api/books/2"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        mockMvc.perform(get("/api/books/2"))
                .andExpect(status().isNotFound());
    }

    @Test
    void createInvalidReturns400AndSavesNothing() throws Exception {
        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "", "author": "Автор", "price": -1, "genre": "Проза" }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/books"))
                .andExpect(jsonPath("$", hasSize(5)));
    }

    @Test
    void deleteUnknownIdReturns404() throws Exception {
        mockMvc.perform(delete("/api/books/999"))
                .andExpect(status().isNotFound());
    }
}
