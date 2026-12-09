package com.ua.bookforhire.repository;

import com.ua.bookforhire.domain.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

/**
 * Доменний контракт сховища книг. Сервіс залежить лише від цього інтерфейсу (DIP).
 * Реалізація — JpaBookRepositoryAdapter (PostgreSQL).
 */
public interface BookRepository {
    List<Book> findAll();
    List<Book> findByGenre(String genre);

    /**
     * Сторінка книг з опційними фільтрами (null або порожній рядок — фільтр вимкнено):
     * genre — точний збіг без урахування регістру; author — частина імені автора.
     * Сортування задає pageable.
     */
    Page<Book> findPage(String genre, String author, Pageable pageable);

    /** Повнотекстовий пошук за словами (FTS), від найрелевантнішої книги. */
    List<Book> search(String query);

    Optional<Book> findById(Long id);
    Book save(Book book);
    boolean deleteById(Long id);
    void deleteAll();   // для чистого старту в інтеграційних тестах

    /** Книги зі знижкою (SQL-view books_discounted: ціна < 200), від найдешевшої. */
    List<Book> findDiscounted();

    /** Кількість книг автора (збережена функція count_books_by_author). */
    long countByAuthor(String author);
}
