package com.ua.bookforhire.service;

import com.ua.bookforhire.domain.Book;
import com.ua.bookforhire.exception.BookNotFoundException;
import com.ua.bookforhire.repository.BookRepository;
import com.ua.bookforhire.service.mapper.BookMapper;
import com.ua.bookforhire.web.dto.BookCardDto;
import com.ua.bookforhire.web.dto.BookDetailDto;
import com.ua.bookforhire.web.dto.BookRequest;
import com.ua.bookforhire.web.dto.PageDto;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.ArrayList;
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
 * Модульний тест сервісу: без Spring і без БД, репозиторій — mock.
 * Те, що сервіс не залежить від реалізації сховища (in-memory чи Postgres), видно саме тут.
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
                "Поезія", "/covers/marusia-churai.jpg", "Історичний роман у віршах.");
    }

    // ---------- findAll ----------

    @Test
    void findAll_withoutGenre_returnsAllBooksAsCards() {
        when(repository.findAll()).thenReturn(List.of(kobzar()));

        List<BookCardDto> cards = service.findAll(null);

        assertThat(cards).extracting(BookCardDto::title).containsExactly("Кобзар");
        verify(repository, never()).findByGenre(anyString());
    }

    @Test
    void findAll_withGenre_usesGenreFilter() {
        when(repository.findByGenre("Поезія")).thenReturn(List.of(kobzar()));

        assertThat(service.findAll("Поезія")).extracting(BookCardDto::id).containsExactly(1L);
        verify(repository, never()).findAll();
    }

    // ---------- findPage (пагінація) ----------

    @Test
    void findPage_mapsPageToPageDtoWithMetadata() {
        Pageable pageable = PageRequest.of(1, 2, Sort.by("price").descending());
        when(repository.findPage("Поезія", pageable))
                .thenReturn(new PageImpl<>(List.of(kobzar()), pageable, 25));

        PageDto<BookCardDto> page = service.findPage("Поезія", pageable);

        assertThat(page.content()).extracting(BookCardDto::title).containsExactly("Кобзар");
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(25);
        assertThat(page.totalPages()).isEqualTo(13);
    }

    @Test
    void findPage_passesPageableUnchangedToRepository() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("year"));
        when(repository.findPage(null, pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        PageDto<BookCardDto> page = service.findPage(null, pageable);

        assertThat(page.content()).isEmpty();
        assertThat(page.totalPages()).isZero();
        verify(repository).findPage(null, pageable);
    }

    // ---------- findById ----------

    @Test
    void findById_existing_returnsDetailDto() {
        when(repository.findById(1L)).thenReturn(Optional.of(kobzar()));

        BookDetailDto dto = service.findById(1L);

        assertThat(dto.id()).isEqualTo(1L);
        assertThat(dto.genre()).isEqualTo("Поезія");
    }

    @Test
    void findById_missing_throwsNotFound() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(999L))
                .isInstanceOf(BookNotFoundException.class)
                .hasMessageContaining("999");
    }

    // ---------- create / update / delete ----------

    @Test
    void create_savesWithoutIdAndReturnsAssignedId() {
        List<Long> idAtSave = new ArrayList<>();
        when(repository.save(any(Book.class))).thenAnswer(inv -> {
            Book b = inv.getArgument(0);
            idAtSave.add(b.getId());           // id у момент виклику save (має бути null)
            b.setId(26L);                      // id призначає БД
            return b;
        });

        BookDetailDto dto = service.create(request());

        verify(repository).save(any(Book.class));
        assertThat(idAtSave).containsExactly((Long) null);
        assertThat(dto.id()).isEqualTo(26L);
    }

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

    @Test
    void delete_missing_throwsNotFound() {
        when(repository.deleteById(999L)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(999L))
                .isInstanceOf(BookNotFoundException.class);
    }

    @Test
    void delete_existing_removesBook() {
        when(repository.deleteById(1L)).thenReturn(true);

        service.delete(1L);

        verify(repository).deleteById(1L);
    }

    // ---------- view / функція ----------

    @Test
    void findDiscounted_mapsBooksToCards() {
        when(repository.findDiscounted()).thenReturn(List.of(kobzar()));

        assertThat(service.findDiscounted()).extracting(BookCardDto::title).containsExactly("Кобзар");
    }

    @Test
    void countByAuthor_delegatesToRepository() {
        when(repository.countByAuthor("Іван Франко")).thenReturn(4L);

        assertThat(service.countByAuthor("Іван Франко")).isEqualTo(4L);
    }
}
