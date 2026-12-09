package com.ua.bookforhire;

import com.jayway.jsonpath.JsonPath;
import com.ua.bookforhire.repository.AuthorRepository;
import com.ua.bookforhire.repository.BookRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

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
 * контролер → сервіс → маппер → JPA-адаптери → БД (з тригером FTS). Нічого не мокається.
 *
 * Тести автономні: перед кожним таблиці очищаються (стартові дані з міграцій теж),
 * і кожен тест сам створює книги через API та перевіряє лише їх.
 */
class BookApiIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookRepository repository;

    @Autowired
    private AuthorRepository authorRepository;

    @BeforeEach
    void clearState() {
        repository.deleteAll();          // спершу книги (зовнішній ключ на авторів)
        authorRepository.deleteAll();
    }

    // ---------- хелпери ----------

    private static String bookJson(String title, String author, String price, int year,
                                   String genre, String description) {
        return """
                { "title": "%s", "author": "%s", "price": %s, "year": %d,
                  "genre": "%s", "coverUrl": "/covers/kobzar.jpg", "description": "%s" }
                """.formatted(title, author, price, year, genre, description);
    }

    /** Створює книгу через POST і повертає її реальний id. */
    private long givenBook(String title, String author, String price, int year,
                           String genre, String description) throws Exception {
        String body = mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson(title, author, price, year, genre, description)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private long givenBook(String title, String genre) throws Exception {
        return givenBook(title, "Тестовий автор", "199.00", 2024, genre, "Опис");
    }

    // ---------- CRUD ----------

    @Test
    void createThenGetOne_returnsSavedBookWithAuthorName() throws Exception {
        long id = givenBook("Маруся Чурай", "Ліна Костенко", "230.00", 1979, "Поезія", "Роман у віршах");

        mockMvc.perform(get("/api/books/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Маруся Чурай"))
                .andExpect(jsonPath("$.author").value("Ліна Костенко"))
                .andExpect(jsonPath("$.year").value(1979));
    }

    @Test
    void twoBooksOfSameAuthor_shareOneAuthorRecord() throws Exception {
        givenBook("Мойсей", "Іван Франко", "150.00", 1905, "Поезія", "Поема");
        givenBook("Захар Беркут", "Іван Франко", "200.00", 1883, "Історична проза", "Повість");

        // функція рахує книги через JOIN з authors — обидві книги прив'язані до одного автора
        mockMvc.perform(get("/api/books/count").param("author", "Іван Франко"))
                .andExpect(content().string("2"));
    }

    @Test
    void update_replacesBookIncludingAuthor() throws Exception {
        long id = givenBook("Стара назва", "Проза");

        mockMvc.perform(put("/api/books/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson("Нова назва", "Інший автор", "150.00", 2000, "Драма", "Опис")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Нова назва"))
                .andExpect(jsonPath("$.author").value("Інший автор"));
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
        mockMvc.perform(get("/api/books/999999"))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/books/999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson("X", "Автор", "10.00", 2000, "Проза", "Опис")))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/books/999999"))
                .andExpect(status().isNotFound());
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

    // ---------- пагінація, сортування, фільтр ----------

    @Test
    void page_splits25BooksIntoPagesOf10() throws Exception {
        for (int i = 1; i <= 25; i++) {
            givenBook("Книга " + i, "Проза");
        }

        mockMvc.perform(get("/api/books/page").param("page", "0").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(10)))
                .andExpect(jsonPath("$.totalElements").value(25))
                .andExpect(jsonPath("$.totalPages").value(3));

        mockMvc.perform(get("/api/books/page").param("page", "2").param("size", "10"))
                .andExpect(jsonPath("$.content", hasSize(5)))
                .andExpect(jsonPath("$.page").value(2));
    }

    @Test
    void page_sortsByPriceDesc() throws Exception {
        givenBook("Середня", "Автор", "220.00", 2000, "Проза", "Опис");
        givenBook("Найдорожча", "Автор", "300.00", 2000, "Проза", "Опис");
        givenBook("Найдешевша", "Автор", "150.00", 2000, "Проза", "Опис");

        mockMvc.perform(get("/api/books/page").param("sort", "price,desc"))
                .andExpect(jsonPath("$.content[0].title").value("Найдорожча"))
                .andExpect(jsonPath("$.content[2].title").value("Найдешевша"));
    }

    @Test
    void page_filtersByAuthorAndGenreWithPagination() throws Exception {
        givenBook("Мойсей", "Іван Франко", "150.00", 1905, "Поезія", "Поема");
        givenBook("Украдене щастя", "Іван Франко", "130.00", 1893, "Драма", "Драма");
        givenBook("Захар Беркут", "Іван Франко", "200.00", 1883, "Історична проза", "Повість");
        givenBook("Кобзар", "Тарас Шевченко", "250.00", 1840, "Поезія", "Збірка");

        mockMvc.perform(get("/api/books/page")
                        .param("author", "Франко").param("size", "2").param("sort", "price,asc"))
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].title").value("Украдене щастя"))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        mockMvc.perform(get("/api/books/page").param("genre", "Поезія").param("author", "Франко"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title").value("Мойсей"));
    }

    @Test
    void page_unknownSortProperty_returns400() throws Exception {
        givenBook("Книга", "Проза");

        mockMvc.perform(get("/api/books/page").param("sort", "nonexistent,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    // ---------- повнотекстовий пошук ----------

    @Test
    void search_findsByWordAndRanksTitleMatchFirst() throws Exception {
        givenBook("Пророки", "Автор", "100.00", 2000, "Поезія", "Поема про Мойсей");
        givenBook("Мойсей", "Іван Франко", "150.00", 1905, "Поезія", "Філософська поема");

        mockMvc.perform(get("/api/books/search").param("q", "Мойсей"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].title").value("Мойсей"))       // слово в назві — вище
                .andExpect(jsonPath("$[1].title").value("Пророки"));
    }

    @Test
    void search_doesNotMatchSubstring() throws Exception {
        givenBook("Кобзар", "Тарас Шевченко", "250.00", 1840, "Поезія", "Збірка");

        mockMvc.perform(get("/api/books/search").param("q", "Кобз"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void search_findsNewAndUpdatedBooksThanksToTrigger() throws Exception {
        long id = givenBook("Тимчасова назва", "Проза");

        mockMvc.perform(put("/api/books/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson("Зачарована Десна", "Олександр Довженко", "170.00", 1956, "Проза", "Кіноповість")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/books/search").param("q", "Десна"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].author").value("Олександр Довженко"));
        mockMvc.perform(get("/api/books/search").param("q", "Тимчасова"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    // ---------- VIEW і функція ----------

    @Test
    void discounted_readsOnlyCheapBooksFromView() throws Exception {
        givenBook("Дешева", "Автор", "150.00", 2000, "Проза", "Опис");
        givenBook("Дорога", "Автор", "250.00", 2000, "Проза", "Опис");

        mockMvc.perform(get("/api/books/discounted"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Дешева"))
                .andExpect(jsonPath("$[0].author").value("Автор"));
    }
}
