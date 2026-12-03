package com.ua.bookforhire.repository;

import com.ua.bookforhire.domain.Author;
import com.ua.bookforhire.domain.Book;
import com.ua.bookforhire.repository.jpa.AuthorJpaRepository;
import com.ua.bookforhire.repository.jpa.BookJpaRepository;
import com.ua.bookforhire.repository.jpa.JpaAuthorRepositoryAdapter;
import com.ua.bookforhire.repository.jpa.JpaBookRepositoryAdapter;
import org.hibernate.Hibernate;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Тести ШАРУ РЕПОЗИТОРІЮ на рівні БД (заняття 2.5).
 *
 * {@code @DataJpaTest} піднімає лише JPA-зріз (сутності, Spring Data репозиторії, Liquibase),
 * без веб-шару й сервісів. За замовчуванням він підмінив би БД вбудованою в пам'яті —
 * {@code @AutoConfigureTestDatabase(replace = NONE)} це вимикає, і тести йдуть проти
 * РЕАЛЬНОГО PostgreSQL у контейнері ({@code @Container @ServiceConnection}).
 * Liquibase накочує на нього всі міграції (зокрема FTS-тригер і GIN-індекс).
 *
 * Автономність: кожен тест — у транзакції, яку {@code @DataJpaTest} ВІДКОЧУЄ наприкінці.
 * На початку тест прибирає стартові дані з міграцій (теж лише в межах своєї транзакції),
 * сам створює свої записи й перевіряє лише їх.
 *
 * Статистика Hibernate (generate_statistics) дозволяє ПОРАХУВАТИ SQL-запити — так тест
 * доводить проблему N+1 і те, що @EntityGraph / JOIN FETCH її прибирають.
 * (Самі запити видно й у лозі тесту: @DataJpaTest вмикає show-sql.)
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
@Import({JpaBookRepositoryAdapter.class, JpaAuthorRepositoryAdapter.class})
class BookRepositoryDataJpaTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> db = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private BookJpaRepository bookJpa;

    @Autowired
    private AuthorJpaRepository authorJpa;

    @Autowired
    private BookRepository repository;   // доменний інтерфейс → JpaBookRepositoryAdapter

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void cleanStartData() {
        bookJpa.deleteAllInBatch();      // стартові книги з міграцій (відкотиться після тесту)
        authorJpa.deleteAllInBatch();
    }

    // ---------- хелпери ----------

    private Author author(String name) {
        return em.persist(new Author(null, name));
    }

    private Book book(String title, Author author, String price, String genre, String description) {
        return em.persist(new Book(null, title, author, new BigDecimal(price), 2000,
                "/covers/kobzar.jpg", description, genre));
    }

    private Statistics statistics() {
        return em.getEntityManager().getEntityManagerFactory()
                .unwrap(SessionFactory.class).getStatistics();
    }

    /** Записати все в БД і «забути» сутності — щоб наступні запити справді йшли в БД. */
    private void flushAndClear() {
        em.flush();
        em.clear();
    }

    // ---------- пагінація і сортування ----------

    @Test
    void page_returnsRequestedSizeAndTotals() {
        Author a = author("Тестовий автор");
        for (int i = 1; i <= 25; i++) {
            book("Книга " + i, a, "100.00", "Проза", "Опис");
        }
        flushAndClear();

        Page<Book> first = bookJpa.findAll(PageRequest.of(0, 10));
        Page<Book> last = bookJpa.findAll(PageRequest.of(2, 10));

        assertThat(first.getContent()).hasSize(10);
        assertThat(first.getTotalElements()).isEqualTo(25);
        assertThat(first.getTotalPages()).isEqualTo(3);
        assertThat(last.getContent()).hasSize(5);
    }

    @Test
    void page_sortsByPriceDesc() {
        Author a = author("Автор");
        book("Середня", a, "200.00", "Проза", null);
        book("Дорога", a, "300.00", "Проза", null);
        book("Дешева", a, "100.00", "Проза", null);
        flushAndClear();

        Page<Book> page = bookJpa.findAll(PageRequest.of(0, 10, Sort.by("price").descending()));

        assertThat(page.getContent()).extracting(Book::getTitle)
                .containsExactly("Дорога", "Середня", "Дешева");
    }

    // ---------- фільтр (JPQL з опційними параметрами) ----------

    @Test
    void filter_byGenre() {
        Author a = author("Автор");
        book("Вірш", a, "100.00", "Поезія", null);
        book("Роман", a, "100.00", "Проза", null);
        flushAndClear();

        Page<Book> page = repository.findPage("Поезія", null, PageRequest.of(0, 10));

        assertThat(page.getContent()).extracting(Book::getTitle).containsExactly("Вірш");
    }

    @Test
    void filter_byPartOfAuthorName_andCombinedWithGenre() {
        Author franko = author("Іван Франко");
        Author shevchenko = author("Тарас Шевченко");
        book("Мойсей", franko, "150.00", "Поезія", null);
        book("Захар Беркут", franko, "200.00", "Історична проза", null);
        book("Кобзар", shevchenko, "250.00", "Поезія", null);
        flushAndClear();

        Page<Book> byAuthor = repository.findPage(null, "Франко", PageRequest.of(0, 10, Sort.by("title")));
        Page<Book> byBoth = repository.findPage("Поезія", "Франко", PageRequest.of(0, 10));

        assertThat(byAuthor.getContent()).extracting(Book::getTitle).containsExactly("Захар Беркут", "Мойсей");
        assertThat(byAuthor.getTotalElements()).isEqualTo(2);
        assertThat(byBoth.getContent()).extracting(Book::getTitle).containsExactly("Мойсей");
    }

    @Test
    void filter_nullParametersMeanNoFilter() {
        Author a = author("Автор");
        book("A", a, "100.00", "Поезія", null);
        book("B", a, "100.00", "Проза", null);
        flushAndClear();

        // напряму JPQL-метод: обидва параметри null → умови вимкнені
        Page<Book> page = bookJpa.filterPage(null, null, PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(2);
    }

    // ---------- повнотекстовий пошук ----------

    @Test
    void search_findsByWord_notSubstring() {
        book("Кобзар", author("Тарас Шевченко"), "250.00", "Поезія", "Збірка поетичних творів.");
        flushAndClear();

        assertThat(repository.search("Кобзар")).extracting(Book::getTitle).containsExactly("Кобзар");
        assertThat(repository.search("Кобз")).isEmpty();          // підрядок — НЕ слово
    }

    @Test
    void search_severalWordsNarrowTheResult() {
        Author a = author("Автор");
        book("Лісова пісня", a, "160.00", "Драма", "Драма-феєрія.");
        book("Ще одна пісня", a, "180.00", "Поезія", "Поема.");
        flushAndClear();

        assertThat(repository.search("пісня")).hasSize(2);
        assertThat(repository.search("Лісова пісня")).extracting(Book::getTitle)
                .containsExactly("Лісова пісня");                   // слова з'єднуються через «І»
    }

    @Test
    void search_findsByAuthorNameAndDescription() {
        book("Мойсей", author("Іван Франко"), "150.00", "Поезія", "Філософська поема.");
        book("Кобзар", author("Тарас Шевченко"), "250.00", "Поезія", "Збірка поетичних творів.");
        flushAndClear();

        assertThat(repository.search("Франко")).extracting(Book::getTitle).containsExactly("Мойсей");
        assertThat(repository.search("поетичних")).extracting(Book::getTitle).containsExactly("Кобзар");
    }

    @Test
    void search_ranksTitleMatchAboveDescriptionMatch() {
        Author a = author("Автор");
        // створюємо СПЕРШУ менш релевантну (менший id), щоб порядок не збігся з id випадково
        book("Пророки", a, "100.00", "Поезія", "Поема в дусі книги Мойсей.");   // слово в описі (вага C)
        book("Мойсей", a, "150.00", "Поезія", "Філософська поема.");              // слово в назві (вага A)
        flushAndClear();

        assertThat(repository.search("Мойсей")).extracting(Book::getTitle)
                .containsExactly("Мойсей", "Пророки");
    }

    @Test
    void search_vectorIsRecalculatedByTriggerOnUpdate() {
        Book b = book("Стара назва", author("Автор"), "100.00", "Проза", null);
        em.flush();

        b.setTitle("Оновлена назва");
        flushAndClear();                                          // UPDATE → тригер перераховує вектор

        assertThat(repository.search("Оновлена")).hasSize(1);
        assertThat(repository.search("Стара")).isEmpty();
    }

    @Test
    void search_blankQuery_returnsEmptyList() {
        book("Кобзар", author("Тарас Шевченко"), "250.00", "Поезія", null);
        flushAndClear();

        assertThat(repository.search("   ")).isEmpty();
    }

    @Test
    void searchFullText_nativeQueryReturnsSameOrderAsAdapter() {
        Author a = author("Автор");
        book("Пророки", a, "100.00", "Поезія", "Книга Мойсей.");
        book("Мойсей", a, "150.00", "Поезія", null);
        flushAndClear();

        assertThat(bookJpa.searchFullText("Мойсей")).extracting(Book::getTitle)
                .containsExactlyElementsOf(repository.search("Мойсей").stream().map(Book::getTitle).toList());
    }

    // ---------- N+1: показати і прибрати ----------

    private void givenFiveBooksOfFiveAuthors() {
        for (int i = 1; i <= 5; i++) {
            book("Книга " + i, author("Автор " + i), "100.00", "Проза", null);
        }
        flushAndClear();
    }

    @Test
    void nPlusOne_naiveListLoadsEveryAuthorWithSeparateQuery() {
        givenFiveBooksOfFiveAuthors();
        Statistics stats = statistics();
        stats.clear();

        List<Book> books = bookJpa.findAllByOrderByIdAsc();           // 1 запит: лише books
        books.forEach(b -> b.getAuthor().getName());                   // + по запиту на кожного автора

        assertThat(stats.getPrepareStatementCount()).isEqualTo(1 + 5); // 1 + N
    }

    @Test
    void entityGraph_loadsAuthorsTogetherWithBooks_singleQuery() {
        givenFiveBooksOfFiveAuthors();
        Statistics stats = statistics();
        stats.clear();

        Page<Book> page = bookJpa.findAll(PageRequest.of(0, 10));     // @EntityGraph("author")
        page.forEach(b -> assertThat(Hibernate.isInitialized(b.getAuthor())).isTrue());
        page.forEach(b -> b.getAuthor().getName());

        // 1 запит із LEFT JOIN authors (count-запит не потрібен: сторінка неповна)
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void joinFetch_filterPageAlsoHasNoNPlusOne() {
        givenFiveBooksOfFiveAuthors();
        Statistics stats = statistics();
        stats.clear();

        Page<Book> page = repository.findPage("Проза", null, PageRequest.of(0, 10));
        page.forEach(b -> b.getAuthor().getName());

        assertThat(page.getContent()).hasSize(5);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void search_usesTwoQueriesRegardlessOfResultSize() {
        Author a = author("Спільний автор");
        for (int i = 1; i <= 5; i++) {
            book("Пісня " + i, author("Автор " + i), "100.00", "Поезія", null);
        }
        book("Інша книга", a, "100.00", "Проза", null);
        flushAndClear();
        Statistics stats = statistics();
        stats.clear();

        List<Book> found = repository.search("Пісня");                // id за релевантністю + книги з авторами
        found.forEach(b -> b.getAuthor().getName());

        assertThat(found).hasSize(5);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(2);
    }

    // ---------- VIEW і функція ----------

    @Test
    void findDiscounted_readsViewWithAuthors() {
        Author a = author("Автор");
        book("Дешева", a, "120.00", "Проза", null);
        book("Ще дешевша", a, "90.00", "Проза", null);
        book("Дорога", a, "500.00", "Проза", null);
        flushAndClear();

        List<Book> discounted = repository.findDiscounted();

        assertThat(discounted).extracting(Book::getTitle).containsExactly("Ще дешевша", "Дешева");
        assertThat(discounted).allSatisfy(b -> assertThat(b.getAuthor().getName()).isEqualTo("Автор"));
    }

    @Test
    void countByAuthor_callsStoredFunction() {
        Author franko = author("Іван Франко");
        book("Мойсей", franko, "150.00", "Поезія", null);
        book("Захар Беркут", franko, "200.00", "Історична проза", null);
        book("Кобзар", author("Тарас Шевченко"), "250.00", "Поезія", null);
        flushAndClear();

        assertThat(repository.countByAuthor("Іван Франко")).isEqualTo(2);
        assertThat(repository.countByAuthor("Невідомий")).isZero();
    }
}
