package com.ua.bookforhire.repository;

import com.ua.bookforhire.domain.Book;

import java.util.List;
import java.util.Optional;

public interface BookRepository {
    List<Book> findAll();
    List<Book> findByGenre(String genre);
    Optional<Book> findById(Long id);
    Book save(Book book);
    boolean deleteById(Long id);
    void deleteAll();   // для чистого старту в наскрізних тестах
}
