package com.ua.bookforhire.service;

import com.ua.bookforhire.domain.Book;
import com.ua.bookforhire.exception.BookNotFoundException;
import com.ua.bookforhire.repository.BookRepository;
import com.ua.bookforhire.service.mapper.BookMapper;
import com.ua.bookforhire.web.dto.BookCardDto;
import com.ua.bookforhire.web.dto.BookDetailDto;
import com.ua.bookforhire.web.dto.BookRequest;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Модульний тест сервісу: без Spring, репозиторій підмінено mock-об'єктом,
 * маппер справжній (він простий і без залежностей).
 */
class BookServiceImplTest {

    private final BookRepository repository = mock(BookRepository.class);
    private final BookMapper mapper = new BookMapper();
    private final BookService service = new BookServiceImpl(repository, mapper);

    private static Book kobzar() {
        return new Book(1L, "Кобзар", "Тарас Шевченко", new BigDecimal("250.00"), 1840,
                "/covers/kobzar.jpg", "Збірка поетичних творів.", "Поезія");
    }

    private static BookRequest request() {
        return new BookRequest("Маруся Чурай", "Ліна Костенко", new BigDecimal("230.00"), 1979,
                "Поезія", "/covers/kobzar.jpg", "Історичний роман у віршах.");
    }

    // ---------- findAll ----------

    @Test
    void findAll_withoutGenre_returnsAllBooksAsCards() {
        when(repository.findAll()).thenReturn(List.of(kobzar()));

        List<BookCardDto> cards = service.findAll(null);

        assertThat(cards).hasSize(1);
        assertThat(cards.get(0).title()).isEqualTo("Кобзар");
        verify(repository, never()).findByGenre(anyString());
    }

    @Test
    void findAll_withGenre_usesGenreFilter() {
        when(repository.findByGenre("Поезія")).thenReturn(List.of(kobzar()));

        List<BookCardDto> cards = service.findAll("Поезія");

        assertThat(cards).extracting(BookCardDto::id).containsExactly(1L);
        verify(repository).findByGenre("Поезія");
        verify(repository, never()).findAll();
    }

    @Test
    void findAll_withBlankGenre_returnsAllBooks() {
        when(repository.findAll()).thenReturn(List.of(kobzar()));

        assertThat(service.findAll("  ")).hasSize(1);
        verify(repository, never()).findByGenre(anyString());
    }

    // ---------- findById ----------

    @Test
    void findById_existing_returnsDetailDto() {
        when(repository.findById(1L)).thenReturn(Optional.of(kobzar()));

        BookDetailDto dto = service.findById(1L);

        assertThat(dto.id()).isEqualTo(1L);
        assertThat(dto.title()).isEqualTo("Кобзар");
        assertThat(dto.genre()).isEqualTo("Поезія");
    }

    @Test
    void findById_missing_throwsNotFound() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(999L))
                .isInstanceOf(BookNotFoundException.class)
                .hasMessageContaining("999");
    }

    // ---------- create ----------

    @Test
    void create_savesWithoutIdAndReturnsAssignedId() {
        when(repository.save(any(Book.class))).thenAnswer(inv -> {
            Book b = inv.getArgument(0);
            b.setId(6L);                       // так робить справжній репозиторій
            return b;
        });

        BookDetailDto dto = service.create(request());

        ArgumentCaptor<Book> saved = ArgumentCaptor.forClass(Book.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getTitle()).isEqualTo("Маруся Чурай");
        assertThat(dto.id()).isEqualTo(6L);
        assertThat(dto.author()).isEqualTo("Ліна Костенко");
    }

    // ---------- update ----------

    @Test
    void update_existing_replacesBookKeepingId() {
        when(repository.findById(1L)).thenReturn(Optional.of(kobzar()));
        when(repository.save(any(Book.class))).thenAnswer(inv -> inv.getArgument(0));

        BookDetailDto dto = service.update(1L, request());

        assertThat(dto.id()).isEqualTo(1L);
        assertThat(dto.title()).isEqualTo("Маруся Чурай");
    }

    @Test
    void update_missing_throwsNotFoundAndDoesNotSave() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(999L, request()))
                .isInstanceOf(BookNotFoundException.class);
        verify(repository, never()).save(any());
    }

    // ---------- delete ----------

    @Test
    void delete_existing_removesBook() {
        when(repository.deleteById(1L)).thenReturn(true);

        service.delete(1L);

        verify(repository).deleteById(1L);
    }

    @Test
    void delete_missing_throwsNotFound() {
        when(repository.deleteById(999L)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(999L))
                .isInstanceOf(BookNotFoundException.class);
    }
}
