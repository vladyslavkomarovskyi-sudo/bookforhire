package com.ua.bookforhire.repository.jpa;

import com.ua.bookforhire.domain.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * Репозиторій Spring Data: findAll / findById / save / deleteById / findAll(Pageable)
 * генерує сам Spring Data. Сервіс про нього не знає — працює через адаптер.
 */
public interface BookJpaRepository extends JpaRepository<Book, Long> {

    /** Похідний метод (derived query): SQL будується за назвою методу. */
    List<Book> findByGenreIgnoreCase(String genre, Sort sort);

    /** Той самий фільтр, але сторінкою: Spring Data додає LIMIT/OFFSET, ORDER BY і count-запит. */
    Page<Book> findByGenreIgnoreCase(String genre, Pageable pageable);

    /** Читання SQL-view books_discounted (створений міграцією 004). */
    @Query(value = "SELECT * FROM books_discounted ORDER BY price, id", nativeQuery = true)
    List<Book> findDiscounted();

    /** Виклик збереженої функції count_books_by_author (створена міграцією 004). */
    @Query(value = "SELECT count_books_by_author(:author)", nativeQuery = true)
    long countByAuthorFunction(@Param("author") String author);
}
