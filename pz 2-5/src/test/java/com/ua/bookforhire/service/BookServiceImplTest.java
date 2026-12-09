package com.ua.bookforhire.service;

import com.ua.bookforhire.domain.Author;
import com.ua.bookforhire.domain.Book;
import com.ua.bookforhire.exception.BookNotFoundException;
import com.ua.bookforhire.repository.AuthorRepository;
import com.ua.bookforhire.repository.BookRepository;
import com.ua.bookforhire.service.mapper.BookMapper;
import com.ua.bookforhire.web.dto.BookCardDto;
import com.ua.bookforhire.web.dto.BookDetailDto;
import com.ua.bookforhire.web.dto.BookRequest;
import com.ua.bookforhire.web.dto.PageDto;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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

/** Модульний тест сервісу: без Spring і без БД, обидва репозиторії — mock. */
class BookServiceImplTest {

    private final BookRepository repository = mock(BookRepository.class);
    private final AuthorRepository authorRepository = mock(AuthorRepository.class);
    private final BookMapper mapper = new BookMapper();
    private final BookService service = new BookServiceImpl(repository, authorRepository, mapper);

    private static final Author SHEVCHENKO = new Author(1L, "Тарас Шевченко");
    private static final Author KOSTENKO = new Author(7L, "Ліна Костенко");

    private static Book kobzar() {
        return new Book(1L, "Кобзар", SHEVCHENKO, new BigDecimal("250.00"), 1840,
                "/covers/kobzar.jpg", "Збірка поетичних творів.", "Поезія");
    }

    private static BookRequest request() {
        return new BookRequest("Маруся Чурай", "Ліна Костенко", new BigDecimal("230.00"), 1979,
                "Поезія", "/covers/marusia-churai.jpg", "Історичний роман у віршах.");
    }

    // ---------- переліки ----------

    @Test
    void findAll_withoutGenre_returnsCardsWithAuthorName() {
        when(repository.findAll()).thenReturn(List.of(kobzar()));

        List<BookCardDto> cards = service.findAll(null);

        assertThat(cards).singleElement().satisfies(c -> {
            assertThat(c.title()).isEqualTo("Кобзар");
            assertThat(c.author()).isEqualTo("Тарас Шевченко");
        });
        verify(repository, never()).findByGenre(anyString());
    }

    @Test
    void findPage_passesFiltersAndMapsMetadata() {
        Pageable pageable = PageRequest.of(1, 2, Sort.by("price").descending());
        when(repository.findPage("Поезія", "Шевч", pageable))
                .thenReturn(new PageImpl<>(List.of(kobzar()), pageable, 25));

        PageDto<BookCardDto> page = service.findPage("Поезія", "Шевч", pageable);

        assertThat(page.content()).extracting(BookCardDto::title).containsExactly("Кобзар");
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(25);
        assertThat(page.totalPages()).isEqualTo(13);
    }

    @Test
    void search_mapsFoundBooksInRepositoryOrder() {
        Book moisei = new Book(21L, "Мойсей", new Author(3L, "Іван Франко"), new BigDecimal("150.00"),
                1905, "/covers/moisei.jpg", "Філософська поема.", "Поезія");
        when(repository.search("поема")).thenReturn(List.of(moisei, kobzar()));

        assertThat(service.search("поема")).extracting(BookCardDto::title)
                .containsExactly("Мойсей", "Кобзар");
    }

    // ---------- findById ----------

    @Test
    void findById_existing_returnsDetailDto() {
        when(repository.findById(1L)).thenReturn(Optional.of(kobzar()));

        BookDetailDto dto = service.findById(1L);

        assertThat(dto.author()).isEqualTo("Тарас Шевченко");
        assertThat(dto.genre()).isEqualTo("Поезія");
    }

    @Test
    void findById_missing_throwsNotFound() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(999L))
                .isInstanceOf(BookNotFoundException.class)
                .hasMessageContaining("999");
    }

    // ---------- create: автор знайдений або створений ----------

    @Test
    void create_withExistingAuthor_reusesItAndDoesNotCreateNew() {
        when(authorRepository.findByName("Ліна Костенко")).thenReturn(Optional.of(KOSTENKO));
        List<Long> idAtSave = new ArrayList<>();
        when(repository.save(any(Book.class))).thenAnswer(inv -> {
            Book b = inv.getArgument(0);
            idAtSave.add(b.getId());           // id у момент виклику save (має бути null)
            b.setId(26L);                      // id призначає БД
            return b;
        });

        BookDetailDto dto = service.create(request());

        ArgumentCaptor<Book> saved = ArgumentCaptor.forClass(Book.class);
        verify(repository).save(saved.capture());
        assertThat(idAtSave).containsExactly((Long) null);
        assertThat(saved.getValue().getAuthor()).isSameAs(KOSTENKO);
        verify(authorRepository, never()).save(any());
        assertThat(dto.id()).isEqualTo(26L);
        assertThat(dto.author()).isEqualTo("Ліна Костенко");
    }

    @Test
    void create_withNewAuthor_createsAuthorFirst() {
        when(authorRepository.findByName("Ліна Костенко")).thenReturn(Optional.empty());
        when(authorRepository.save(any(Author.class))).thenAnswer(inv -> {
            Author a = inv.getArgument(0);
            a.setId(99L);
            return a;
        });
        when(repository.save(any(Book.class))).thenAnswer(inv -> inv.getArgument(0));

        BookDetailDto dto = service.create(request());

        ArgumentCaptor<Author> newAuthor = ArgumentCaptor.forClass(Author.class);
        verify(authorRepository).save(newAuthor.capture());
        assertThat(newAuthor.getValue().getName()).isEqualTo("Ліна Костенко");
        assertThat(dto.author()).isEqualTo("Ліна Костенко");
    }

    // ---------- update / delete ----------

    @Test
    void update_existing_replacesBookKeepingId() {
        when(repository.findById(1L)).thenReturn(Optional.of(kobzar()));
        when(authorRepository.findByName("Ліна Костенко")).thenReturn(Optional.of(KOSTENKO));
        when(repository.save(any(Book.class))).thenAnswer(inv -> inv.getArgument(0));

        BookDetailDto dto = service.update(1L, request());

        assertThat(dto.id()).isEqualTo(1L);
        assertThat(dto.title()).isEqualTo("Маруся Чурай");
        assertThat(dto.author()).isEqualTo("Ліна Костенко");
    }

    @Test
    void update_missing_throwsNotFoundAndDoesNotSave() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(999L, request()))
                .isInstanceOf(BookNotFoundException.class);
        verify(repository, never()).save(any());
        verify(authorRepository, never()).save(any());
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
