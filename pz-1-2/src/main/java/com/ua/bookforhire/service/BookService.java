package com.ua.bookforhire.service;

import com.ua.bookforhire.web.dto.BookCardDto;
import com.ua.bookforhire.web.dto.BookDetailDto;
import com.ua.bookforhire.web.dto.BookRequest;

import java.util.List;

public interface BookService {
    List<BookCardDto> findAll(String genre);   // фільтр за жанром (null = усі)
    BookDetailDto findById(Long id);
    BookDetailDto create(BookRequest request);
    BookDetailDto update(Long id, BookRequest request);
    void delete(Long id);
}
