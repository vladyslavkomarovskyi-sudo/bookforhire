package com.ua.bookforhire.web;

import com.ua.bookforhire.exception.BookNotFoundException;
import com.ua.bookforhire.service.BookService;
import com.ua.bookforhire.web.dto.BookCardDto;
import com.ua.bookforhire.web.dto.BookDetailDto;
import com.ua.bookforhire.web.dto.BookRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Інтеграційний тест-зріз веб-шару: піднімається лише Spring MVC
 * (BookController + GlobalExceptionHandler), сервіс навмисно замокано.
 */
@WebMvcTest(BookController.class)
class BookControllerTest {

    private static final String VALID_JSON = """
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

    /** Порожні назва/автор/жанр і від'ємна ціна — 4 порушення. */
    private static final String INVALID_JSON = """
            { "title": "", "author": " ", "price": -5, "genre": "" }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private BookService bookService;

    private static BookDetailDto detail(long id, String title) {
        return new BookDetailDto(id, title, "Ліна Костенко", new BigDecimal("230.00"), 1979,
                "/covers/kobzar.jpg", "Історичний роман у віршах.", "Поезія");
    }

    // ---------- GET список ----------

    @Test
    void list_returns200WithCards() throws Exception {
        when(bookService.findAll(null)).thenReturn(List.of(
                new BookCardDto(1L, "Кобзар", "Тарас Шевченко", new BigDecimal("250.00"), "/covers/kobzar.jpg"),
                new BookCardDto(2L, "Тіні забутих предків", "Михайло Коцюбинський", new BigDecimal("180.00"), "/covers/tini.jpg")));

        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].title").value("Кобзар"))
                .andExpect(jsonPath("$[1].coverUrl").value("/covers/tini.jpg"));
    }

    @Test
    void list_passesGenreFilterToService() throws Exception {
        when(bookService.findAll("Проза")).thenReturn(List.of());

        mockMvc.perform(get("/api/books").param("genre", "Проза"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        verify(bookService).findAll("Проза");
    }

    // ---------- GET один ----------

    @Test
    void getOne_returns200WithDetails() throws Exception {
        when(bookService.findById(1L)).thenReturn(detail(1L, "Маруся Чурай"));

        mockMvc.perform(get("/api/books/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Маруся Чурай"))
                .andExpect(jsonPath("$.genre").value("Поезія"))
                .andExpect(jsonPath("$.year").value(1979));
    }

    @Test
    void getOne_missing_returns404WithErrorBody() throws Exception {
        when(bookService.findById(999L)).thenThrow(new BookNotFoundException(999L));

        mockMvc.perform(get("/api/books/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Книгу з id=999 не знайдено"))
                .andExpect(jsonPath("$.details").isArray())
                .andExpect(jsonPath("$.details", hasSize(0)));
    }

    @Test
    void getOne_notANumber_returns400WithErrorBody() throws Exception {
        mockMvc.perform(get("/api/books/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"));

        verify(bookService, never()).findById(anyLong());
    }

    // ---------- POST ----------

    @Test
    void create_valid_returns201WithCreatedBook() throws Exception {
        when(bookService.create(any(BookRequest.class))).thenReturn(detail(6L, "Маруся Чурай"));

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(6))
                .andExpect(jsonPath("$.title").value("Маруся Чурай"));
    }

    @Test
    void create_invalid_returns400WithValidationDetails() throws Exception {
        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVALID_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Помилка валідації"))
                .andExpect(jsonPath("$.details").isArray())
                .andExpect(jsonPath("$.details", hasSize(4)))
                .andExpect(jsonPath("$.details", hasItem("title: назва обов'язкова")))
                .andExpect(jsonPath("$.details", hasItem("price: ціна має бути додатною")));

        verify(bookService, never()).create(any());   // до сервісу невалідні дані не доходять
    }

    @Test
    void create_malformedJson_returns400() throws Exception {
        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ це не json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details").isArray());

        verify(bookService, never()).create(any());
    }

    // ---------- PUT ----------

    @Test
    void update_existing_returns200() throws Exception {
        when(bookService.update(eq(1L), any(BookRequest.class))).thenReturn(detail(1L, "Маруся Чурай"));

        mockMvc.perform(put("/api/books/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.author").value("Ліна Костенко"));
    }

    @Test
    void update_missing_returns404WithErrorBody() throws Exception {
        when(bookService.update(eq(999L), any(BookRequest.class)))
                .thenThrow(new BookNotFoundException(999L));

        mockMvc.perform(put("/api/books/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Книгу з id=999 не знайдено"));
    }

    @Test
    void update_invalid_returns400() throws Exception {
        mockMvc.perform(put("/api/books/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVALID_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details", hasSize(4)));

        verify(bookService, never()).update(anyLong(), any());
    }

    // ---------- DELETE ----------

    @Test
    void delete_existing_returns204WithoutBody() throws Exception {
        mockMvc.perform(delete("/api/books/2"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(bookService).delete(2L);
    }

    @Test
    void delete_missing_returns404WithErrorBody() throws Exception {
        doThrow(new BookNotFoundException(999L)).when(bookService).delete(999L);

        mockMvc.perform(delete("/api/books/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"));
    }
}
