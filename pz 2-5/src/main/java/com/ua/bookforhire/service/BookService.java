package com.ua.bookforhire.service;

import com.ua.bookforhire.web.dto.BookCardDto;
import com.ua.bookforhire.web.dto.BookDetailDto;
import com.ua.bookforhire.web.dto.BookRequest;
import com.ua.bookforhire.web.dto.PageDto;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface BookService {
    List<BookCardDto> findAll(String genre);   // фільтр за жанром (null = усі)

    /** Сторінка карток; фільтри genre / author опційні, сортування — у pageable. */
    PageDto<BookCardDto> findPage(String genre, String author, Pageable pageable);

    /** Повнотекстовий пошук за словами, від найрелевантнішої книги. */
    List<BookCardDto> search(String query);

    BookDetailDto findById(Long id);
    BookDetailDto create(BookRequest request);
    BookDetailDto update(Long id, BookRequest request);
    void delete(Long id);

    /** Книги зі знижкою (SQL-view). */
    List<BookCardDto> findDiscounted();

    /** Кількість книг автора (збережена функція). */
    long countByAuthor(String author);
}
