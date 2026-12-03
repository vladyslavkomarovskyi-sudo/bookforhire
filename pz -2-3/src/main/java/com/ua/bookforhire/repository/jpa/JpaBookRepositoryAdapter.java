package com.ua.bookforhire.repository.jpa;

import com.ua.bookforhire.domain.Book;
import com.ua.bookforhire.repository.BookRepository;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Адаптер: реалізує НАШ доменний BookRepository, делегуючи у Spring Data (BookJpaRepository).
 *
 * Саме це й робить заміну сховища непомітною для сервісу й контролера (DIP):
 * вони, як і раніше, залежать від інтерфейсу BookRepository.
 * {@code @Primary} — основна реалізація, якщо в контексті кілька кандидатів;
 * {@code @Profile("!inmemory")} — вимикається, коли запускаємо з профілем in-memory.
 */
@Repository
@Primary
@Profile("!inmemory")
public class JpaBookRepositoryAdapter implements BookRepository {

    private static final Sort BY_ID = Sort.by("id");

    private final BookJpaRepository jpa;

    public JpaBookRepositoryAdapter(BookJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public List<Book> findAll() {
        return jpa.findAll(BY_ID);
    }

    @Override
    public List<Book> findByGenre(String genre) {
        return jpa.findByGenreIgnoreCase(genre, BY_ID);
    }

    @Override
    public Page<Book> findPage(String genre, Pageable pageable) {
        return (genre == null || genre.isBlank())
                ? jpa.findAll(pageable)
                : jpa.findByGenreIgnoreCase(genre, pageable);
    }

    @Override
    public Optional<Book> findById(Long id) {
        return jpa.findById(id);
    }

    @Override
    public Book save(Book book) {
        return jpa.save(book);
    }

    @Override
    public boolean deleteById(Long id) {
        if (!jpa.existsById(id)) {
            return false;
        }
        jpa.deleteById(id);
        return true;
    }

    @Override
    public void deleteAll() {
        jpa.deleteAllInBatch();
    }

    @Override
    public List<Book> findDiscounted() {
        return jpa.findDiscounted();
    }

    @Override
    public long countByAuthor(String author) {
        return jpa.countByAuthorFunction(author);
    }
}
