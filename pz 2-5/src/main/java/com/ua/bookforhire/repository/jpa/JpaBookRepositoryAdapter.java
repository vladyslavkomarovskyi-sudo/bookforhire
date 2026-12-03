package com.ua.bookforhire.repository.jpa;

import com.ua.bookforhire.domain.Book;
import com.ua.bookforhire.repository.BookRepository;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Адаптер: реалізує доменний BookRepository, делегуючи у Spring Data (BookJpaRepository).
 * Сервіс і контролер залежать лише від інтерфейсу BookRepository (DIP).
 */
@Repository
@Primary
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
    public Page<Book> findPage(String genre, String author, Pageable pageable) {
        String genreParam = blankToNull(genre);
        String authorPattern = blankToNull(author) == null ? null : "%" + author.trim() + "%";
        if (genreParam == null && authorPattern == null) {
            return jpa.findAll(pageable);                 // без фільтрів — @EntityGraph-версія
        }
        return jpa.filterPage(genreParam, authorPattern, pageable);
    }

    @Override
    public List<Book> search(String query) {
        if (blankToNull(query) == null) {
            return List.of();
        }
        return findByIdsKeepingOrder(jpa.searchIds(query.trim()));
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
        return findByIdsKeepingOrder(jpa.findDiscountedIds());
    }

    @Override
    public long countByAuthor(String author) {
        return jpa.countByAuthorFunction(author.trim());
    }

    /**
     * Дістає книги з авторами ОДНИМ запитом (findAllByIdIn з @EntityGraph) і повертає їх
     * у порядку переданих id (порядок релевантності / ціни з нативного запиту).
     */
    private List<Book> findByIdsKeepingOrder(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, Integer> position = new HashMap<>();
        for (int i = 0; i < ids.size(); i++) {
            position.put(ids.get(i), i);
        }
        return jpa.findAllByIdIn(ids).stream()
                .sorted(Comparator.comparing(b -> position.get(b.getId())))
                .toList();
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
