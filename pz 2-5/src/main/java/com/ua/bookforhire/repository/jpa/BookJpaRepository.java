package com.ua.bookforhire.repository.jpa;

import com.ua.bookforhire.domain.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Репозиторій Spring Data для книг.
 *
 * Зв'язок Book.author — LAZY. Щоб перелік, який читає ім'я автора кожної книги, не давав
 * N+1 запитів, методи переліку підвантажують автора РАЗОМ із книгами:
 *  - {@code @EntityGraph(attributePaths = "author")} — Spring Data додає до запиту LEFT JOIN автора;
 *  - або явний {@code JOIN FETCH} у JPQL (метод filterPage).
 */
public interface BookJpaRepository extends JpaRepository<Book, Long> {

    // ---------- переліки без N+1 (@EntityGraph) ----------

    @Override
    @EntityGraph(attributePaths = "author")
    List<Book> findAll(Sort sort);

    @Override
    @EntityGraph(attributePaths = "author")
    Page<Book> findAll(Pageable pageable);

    @Override
    @EntityGraph(attributePaths = "author")
    Optional<Book> findById(Long id);

    /** Похідний метод (derived query): WHERE upper(genre) = upper(?) + автор одразу. */
    @EntityGraph(attributePaths = "author")
    List<Book> findByGenreIgnoreCase(String genre, Sort sort);

    /** Книги за списком id разом з авторами (другий крок пошуку та view). */
    @EntityGraph(attributePaths = "author")
    List<Book> findAllByIdIn(Collection<Long> ids);

    /**
     * Фільтр з ОПЦІЙНИМИ параметрами (JPQL) + пагінація.
     * null-параметр вимикає свою умову. Параметри обгорнуто в CAST(... AS string), щоб
     * PostgreSQL знав їхній тип навіть для null (граблі з 2.1). Шаблон '%...%' для автора
     * будує адаптер. JOIN FETCH — явна альтернатива @EntityGraph: автор у тому ж запиті.
     * Для Page з JOIN FETCH потрібен окремий countQuery (без FETCH).
     */
    @Query(value = """
            SELECT b FROM Book b JOIN FETCH b.author a
            WHERE (CAST(:genre AS string) IS NULL OR upper(b.genre) = upper(CAST(:genre AS string)))
              AND (CAST(:authorPattern AS string) IS NULL OR upper(a.name) LIKE upper(CAST(:authorPattern AS string)))
            """,
            countQuery = """
            SELECT count(b) FROM Book b JOIN b.author a
            WHERE (CAST(:genre AS string) IS NULL OR upper(b.genre) = upper(CAST(:genre AS string)))
              AND (CAST(:authorPattern AS string) IS NULL OR upper(a.name) LIKE upper(CAST(:authorPattern AS string)))
            """)
    Page<Book> filterPage(@Param("genre") String genre,
                          @Param("authorPattern") String authorPattern,
                          Pageable pageable);

    // ---------- повнотекстовий пошук (нативний SQL — у JPQL немає операторів FTS) ----------

    /**
     * Крок 1 пошуку: id книг, чий search_vector відповідає запиту, від найрелевантнішої.
     *  - plainto_tsquery('simple', :q) — сирий текст користувача → tsquery (слова через «І»);
     *  - @@ — чи відповідає документ (tsvector) запиту (tsquery);
     *  - ts_rank — оцінка релевантності (з урахуванням ваг A/B/C із тригера).
     * Повертаємо лише id: самі книги з авторами дістає findAllByIdIn (без N+1).
     */
    @Query(value = """
            SELECT b.id FROM books b
            WHERE b.search_vector @@ plainto_tsquery('simple', :q)
            ORDER BY ts_rank(b.search_vector, plainto_tsquery('simple', :q)) DESC, b.id
            """, nativeQuery = true)
    List<Long> searchIds(@Param("q") String q);

    /** Варіант «як у скелеті завдання»: одразу книги (автори потім ліниво — N+1 на результатах). */
    @Query(value = """
            SELECT * FROM books
            WHERE search_vector @@ plainto_tsquery('simple', :q)
            ORDER BY ts_rank(search_vector, plainto_tsquery('simple', :q)) DESC, id
            """, nativeQuery = true)
    List<Book> searchFullText(@Param("q") String q);

    // ---------- VIEW і функція (з 2.3, перестворені міграцією 005) ----------

    /** id книг зі знижкою — читання SQL-view books_discounted. */
    @Query(value = "SELECT id FROM books_discounted ORDER BY price, id", nativeQuery = true)
    List<Long> findDiscountedIds();

    /** Виклик збереженої функції count_books_by_author. */
    @Query(value = "SELECT count_books_by_author(:author)", nativeQuery = true)
    long countByAuthorFunction(@Param("author") String author);

    // ---------- лише для демонстрації N+1 (тест BookRepositoryDataJpaTest) ----------

    /** Наївний перелік БЕЗ підвантаження автора: читання автора кожної книги дасть 1 + N запитів. */
    List<Book> findAllByOrderByIdAsc();
}
