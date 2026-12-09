package com.ua.bookforhire.repository;

import com.ua.bookforhire.domain.Book;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** Модульний тест in-memory репозиторію (без Spring). */
class InMemoryBookRepositoryTest {

    private final InMemoryBookRepository repository = new InMemoryBookRepository();

    private static Book book(String title, String genre) {
        return new Book(null, title, "Автор", new BigDecimal("100.00"), 2000, null, null, genre);
    }

    @Test
    void save_assignsSequentialIds() {
        Book first = repository.save(book("A", "Проза"));
        Book second = repository.save(book("B", "Поезія"));

        assertThat(first.getId()).isEqualTo(1L);
        assertThat(second.getId()).isEqualTo(2L);
        assertThat(repository.findAll()).extracting(Book::getTitle).containsExactly("A", "B");
    }

    @Test
    void save_withExistingId_replacesBook() {
        Book saved = repository.save(book("A", "Проза"));
        saved.setTitle("A2");

        repository.save(saved);

        assertThat(repository.findAll()).hasSize(1);
        assertThat(repository.findById(saved.getId()).orElseThrow().getTitle()).isEqualTo("A2");
    }

    @Test
    void findByGenre_ignoresCase() {
        repository.save(book("A", "Проза"));
        repository.save(book("B", "Поезія"));

        assertThat(repository.findByGenre("ПРОЗА")).extracting(Book::getTitle).containsExactly("A");
    }

    @Test
    void deleteById_returnsWhetherBookExisted() {
        Book saved = repository.save(book("A", "Проза"));

        assertThat(repository.deleteById(saved.getId())).isTrue();
        assertThat(repository.deleteById(saved.getId())).isFalse();
        assertThat(repository.findById(saved.getId())).isEmpty();
    }

    @Test
    void deleteAll_clearsStorage() {
        repository.save(book("A", "Проза"));
        repository.deleteAll();

        assertThat(repository.findAll()).isEmpty();
    }
}
