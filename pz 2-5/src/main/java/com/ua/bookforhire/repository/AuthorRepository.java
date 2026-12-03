package com.ua.bookforhire.repository;

import com.ua.bookforhire.domain.Author;

import java.util.Optional;

/** Доменний контракт сховища авторів (реалізація — JpaAuthorRepositoryAdapter). */
public interface AuthorRepository {
    Optional<Author> findByName(String name);   // без урахування регістру
    Author save(Author author);
    void deleteAll();   // для чистого старту в інтеграційних тестах
}
