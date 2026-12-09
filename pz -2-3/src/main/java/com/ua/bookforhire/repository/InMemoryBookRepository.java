package com.ua.bookforhire.repository;

import com.ua.bookforhire.domain.Book;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

/**
 * Стара реалізація в пам'яті. Лишилась, але активна ЛИШЕ під профілем "inmemory"
 * (--spring.profiles.active=inmemory). За замовчуванням працює JpaBookRepositoryAdapter.
 */
@Repository
@Profile("inmemory")
public class InMemoryBookRepository implements BookRepository {

    static final BigDecimal DISCOUNT_THRESHOLD = new BigDecimal("200");

    /** Поля, за якими можна сортувати (ті самі імена, що й у сутності). */
    private static final Map<String, Function<Book, Comparable<?>>> SORTABLE = Map.of(
            "id", Book::getId,
            "title", Book::getTitle,
            "author", Book::getAuthor,
            "price", Book::getPrice,
            "year", Book::getYear,
            "genre", Book::getGenre
    );

    private final Map<Long, Book> storage = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public List<Book> findAll() {
        List<Book> books = new ArrayList<>(storage.values());
        books.sort(Comparator.comparing(Book::getId));
        return books;
    }

    @Override
    public List<Book> findByGenre(String genre) {
        return storage.values().stream()
                .filter(b -> genre.equalsIgnoreCase(b.getGenre()))
                .sorted(Comparator.comparing(Book::getId))
                .toList();
    }

    @Override
    public Page<Book> findPage(String genre, Pageable pageable) {
        List<Book> filtered = (genre == null || genre.isBlank()) ? findAll() : findByGenre(genre);
        List<Book> sorted = new ArrayList<>(filtered);
        if (pageable.getSort().isSorted()) {
            sorted.sort(comparatorFor(pageable.getSort()));
        }
        if (pageable.isUnpaged()) {
            return new PageImpl<>(sorted, pageable, sorted.size());
        }
        int from = (int) Math.min(pageable.getOffset(), sorted.size());
        int to = Math.min(from + pageable.getPageSize(), sorted.size());
        return new PageImpl<>(sorted.subList(from, to), pageable, sorted.size());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Comparator<Book> comparatorFor(Sort sort) {
        Comparator<Book> result = null;
        for (Sort.Order order : sort) {
            Function<Book, Comparable<?>> key = SORTABLE.get(order.getProperty());
            if (key == null) {
                throw new InvalidDataAccessApiUsageException(
                        "No property '" + order.getProperty() + "' found for type 'Book'");
            }
            Comparator<Book> c = Comparator.comparing(
                    b -> (Comparable) key.apply(b), Comparator.nullsLast(Comparator.naturalOrder()));
            if (order.isDescending()) {
                c = c.reversed();
            }
            result = (result == null) ? c : result.thenComparing(c);
        }
        return result;
    }

    @Override
    public Optional<Book> findById(Long id) {
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public Book save(Book book) {
        if (book.getId() == null) {
            book.setId(sequence.incrementAndGet());
        }
        storage.put(book.getId(), book);
        return book;
    }

    @Override
    public boolean deleteById(Long id) {
        return storage.remove(id) != null;
    }

    @Override
    public void deleteAll() {
        storage.clear();
    }

    @Override
    public List<Book> findDiscounted() {
        return storage.values().stream()
                .filter(b -> b.getPrice() != null && b.getPrice().compareTo(DISCOUNT_THRESHOLD) < 0)
                .sorted(Comparator.comparing(Book::getPrice).thenComparing(Book::getId))
                .toList();
    }

    @Override
    public long countByAuthor(String author) {
        return storage.values().stream()
                .filter(b -> author.equalsIgnoreCase(b.getAuthor()))
                .count();
    }
}
