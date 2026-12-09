package com.ua.bookforhire.repository;

import com.ua.bookforhire.domain.Book;
import org.junit.jupiter.api.Test;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Модульний тест in-memory реалізації (профіль "inmemory"), без Spring. */
class InMemoryBookRepositoryTest {

    private final InMemoryBookRepository repository = new InMemoryBookRepository();

    private Book book(String title, String author, String price, String genre) {
        return repository.save(new Book(null, title, author, new BigDecimal(price), 2000, null, null, genre));
    }

    @Test
    void save_assignsSequentialIds() {
        Book first = book("A", "Автор", "100.00", "Проза");
        Book second = book("B", "Автор", "100.00", "Поезія");

        assertThat(first.getId()).isEqualTo(1L);
        assertThat(second.getId()).isEqualTo(2L);
        assertThat(repository.findAll()).extracting(Book::getTitle).containsExactly("A", "B");
    }

    @Test
    void findByGenre_ignoresCase() {
        book("A", "Автор", "100.00", "Проза");
        book("B", "Автор", "100.00", "Поезія");

        assertThat(repository.findByGenre("ПРОЗА")).extracting(Book::getTitle).containsExactly("A");
    }

    @Test
    void findPage_slicesAndCounts() {
        for (int i = 1; i <= 25; i++) {
            book("Книга " + i, "Автор", "100.00", "Проза");
        }

        Page<Book> last = repository.findPage(null, PageRequest.of(2, 10));

        assertThat(last.getContent()).hasSize(5);
        assertThat(last.getTotalElements()).isEqualTo(25);
        assertThat(last.getTotalPages()).isEqualTo(3);
    }

    @Test
    void findPage_sortsAndFilters() {
        book("A", "Автор", "300.00", "Проза");
        book("B", "Автор", "100.00", "Проза");
        book("C", "Автор", "200.00", "Поезія");

        Page<Book> page = repository.findPage("проза", PageRequest.of(0, 10, Sort.by("price").descending()));

        assertThat(page.getContent()).extracting(Book::getTitle).containsExactly("A", "B");
    }

    @Test
    void findPage_unknownSortProperty_throws() {
        book("A", "Автор", "100.00", "Проза");

        assertThatThrownBy(() -> repository.findPage(null, PageRequest.of(0, 10, Sort.by("nonexistent"))))
                .isInstanceOf(InvalidDataAccessApiUsageException.class);
    }

    @Test
    void deleteById_returnsWhetherBookExisted() {
        Book saved = book("A", "Автор", "100.00", "Проза");

        assertThat(repository.deleteById(saved.getId())).isTrue();
        assertThat(repository.deleteById(saved.getId())).isFalse();
    }

    @Test
    void findDiscounted_returnsBooksCheaperThan200SortedByPrice() {
        book("Дешева", "Автор", "150.00", "Проза");
        book("Рівно 200", "Автор", "200.00", "Проза");
        book("Ще дешевша", "Автор", "90.00", "Проза");

        assertThat(repository.findDiscounted()).extracting(Book::getTitle)
                .containsExactly("Ще дешевша", "Дешева");
    }

    @Test
    void countByAuthor_ignoresCase() {
        book("A", "Іван Франко", "100.00", "Проза");
        book("B", "іван франко", "100.00", "Проза");
        book("C", "Леся Українка", "100.00", "Драма");

        assertThat(repository.countByAuthor("Іван Франко")).isEqualTo(2);
    }
}
