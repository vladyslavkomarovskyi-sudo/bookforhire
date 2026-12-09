package com.ua.bookforhire.repository;

import com.ua.bookforhire.domain.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

/**
 * Доменний контракт сховища книг. Сервіс залежить лише від цього інтерфейсу (DIP):
 * реалізацію можна замінити (in-memory → PostgreSQL), не чіпаючи сервіс і контролер.
 */
public interface BookRepository {
    List<Book> findAll();
    List<Book> findByGenre(String genre);

    /** Сторінка книг; genre == null або порожній — без фільтра. Сортування задає pageable. */
    Page<Book> findPage(String genre, Pageable pageable);

    Optional<Book> findById(Long id);
    Book save(Book book);
    boolean deleteById(Long id);
    void deleteAll();   // для чистого старту в інтеграційних тестах

    /** Книги зі знижкою (SQL-view books_discounted: ціна < 200), від найдешевшої. */
    List<Book> findDiscounted();

    /** Кількість книг автора (збережена функція count_books_by_author). */
    long countByAuthor(String author);
}
