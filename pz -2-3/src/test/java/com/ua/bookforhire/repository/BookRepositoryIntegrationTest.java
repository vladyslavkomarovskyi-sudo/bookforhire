package com.ua.bookforhire.repository;

import com.ua.bookforhire.AbstractIntegrationTest;
import com.ua.bookforhire.domain.Book;
import com.ua.bookforhire.repository.jpa.JpaBookRepositoryAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Доменний BookRepository напряму проти реального PostgreSQL.
 * Перевіряє, що в контексті саме JPA-адаптер (DIP) і що він коректно працює з БД.
 */
class BookRepositoryIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private BookRepository repository;

    @BeforeEach
    void clearState() {
        repository.deleteAll();
    }

    private Book given(String title, String author, String price, String genre) {
        return repository.save(new Book(null, title, author, new BigDecimal(price), 2000,
                "/covers/kobzar.jpg", "Опис", genre));
    }

    @Test
    void activeImplementationIsJpaAdapter() {
        assertThat(repository).isInstanceOf(JpaBookRepositoryAdapter.class);
    }

    @Test
    void save_assignsIdFromDatabase_andFindByIdReturnsIt() {
        Book saved = given("Кобзар", "Тарас Шевченко", "250.00", "Поезія");

        assertThat(saved.getId()).isNotNull();
        assertThat(repository.findById(saved.getId()))
                .hasValueSatisfying(b -> assertThat(b.getTitle()).isEqualTo("Кобзар"));
    }

    @Test
    void findPage_appliesFilterSortAndPaging() {
        given("A", "Автор", "300.00", "Проза");
        given("B", "Автор", "100.00", "Проза");
        given("C", "Автор", "200.00", "Проза");
        given("D", "Автор", "50.00", "Поезія");

        Page<Book> page = repository.findPage("Проза", PageRequest.of(0, 2, Sort.by("price")));

        assertThat(page.getContent()).extracting(Book::getTitle).containsExactly("B", "C");
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getTotalPages()).isEqualTo(2);
    }

    @Test
    void findPage_withoutGenre_returnsAll() {
        given("A", "Автор", "300.00", "Проза");
        given("B", "Автор", "100.00", "Поезія");

        Page<Book> page = repository.findPage(null, PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(2);
    }

    @Test
    void deleteById_returnsWhetherBookExisted() {
        Book saved = given("A", "Автор", "100.00", "Проза");

        assertThat(repository.deleteById(saved.getId())).isTrue();
        assertThat(repository.deleteById(saved.getId())).isFalse();
    }

    @Test
    void findDiscounted_readsView() {
        given("Дешева", "Автор", "120.00", "Проза");
        given("Ще дешевша", "Автор", "90.00", "Проза");
        given("Дорога", "Автор", "500.00", "Проза");

        assertThat(repository.findDiscounted())
                .extracting(Book::getTitle)
                .containsExactly("Ще дешевша", "Дешева");
    }

    @Test
    void countByAuthor_callsStoredFunction() {
        given("Мойсей", "Іван Франко", "150.00", "Поезія");
        given("Захар Беркут", "Іван Франко", "200.00", "Історична проза");
        given("Кобзар", "Тарас Шевченко", "250.00", "Поезія");

        assertThat(repository.countByAuthor("Іван Франко")).isEqualTo(2);
        assertThat(repository.countByAuthor("Невідомий")).isZero();
    }
}
