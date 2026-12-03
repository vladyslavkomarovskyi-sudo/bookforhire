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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Сервіс залежить лише від інтерфейсів репозиторіїв (DIP).
 *
 * {@code @Transactional(readOnly = true)} на класі: OSIV вимкнено, а автор книги завантажується
 * ліниво, тож мапінг (який читає ім'я автора) має відбуватися всередині транзакції.
 * Змінювальні методи позначені {@code @Transactional} окремо.
 */
@Service
@Transactional(readOnly = true)
public class BookServiceImpl implements BookService {

    private final BookRepository repository;
    private final AuthorRepository authorRepository;
    private final BookMapper mapper;

    public BookServiceImpl(BookRepository repository, AuthorRepository authorRepository, BookMapper mapper) {
        this.repository = repository;
        this.authorRepository = authorRepository;
        this.mapper = mapper;
    }

    @Override
    public List<BookCardDto> findAll(String genre) {
        List<Book> books = (genre == null || genre.isBlank())
                ? repository.findAll()
                : repository.findByGenre(genre);
        return books.stream().map(mapper::toCard).toList();
    }

    @Override
    public PageDto<BookCardDto> findPage(String genre, String author, Pageable pageable) {
        Page<Book> page = repository.findPage(genre, author, pageable);
        return new PageDto<>(
                page.getContent().stream().map(mapper::toCard).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }

    @Override
    public List<BookCardDto> search(String query) {
        return repository.search(query).stream().map(mapper::toCard).toList();
    }

    @Override
    public BookDetailDto findById(Long id) {
        Book book = repository.findById(id)
                .orElseThrow(() -> new BookNotFoundException(id));
        return mapper.toDetail(book);
    }

    @Override
    @Transactional
    public BookDetailDto create(BookRequest request) {
        Book book = mapper.toDomain(request, findOrCreateAuthor(request.author()));
        book.setId(null);
        return mapper.toDetail(repository.save(book));
    }

    @Override
    @Transactional
    public BookDetailDto update(Long id, BookRequest request) {
        repository.findById(id).orElseThrow(() -> new BookNotFoundException(id));
        Book book = mapper.toDomain(request, findOrCreateAuthor(request.author()));
        book.setId(id);
        return mapper.toDetail(repository.save(book));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!repository.deleteById(id)) {
            throw new BookNotFoundException(id);
        }
    }

    @Override
    public List<BookCardDto> findDiscounted() {
        return repository.findDiscounted().stream().map(mapper::toCard).toList();
    }

    @Override
    public long countByAuthor(String author) {
        return repository.countByAuthor(author);
    }

    /** Автор за іменем (без урахування регістру); якщо такого ще немає — створюємо. */
    private Author findOrCreateAuthor(String name) {
        String trimmed = name.trim();
        return authorRepository.findByName(trimmed)
                .orElseGet(() -> authorRepository.save(new Author(null, trimmed)));
    }
}
