package com.ua.bookforhire.repository.jpa;

import com.ua.bookforhire.domain.Author;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AuthorJpaRepository extends JpaRepository<Author, Long> {

    /** Похідний метод: WHERE upper(name) = upper(?). */
    Optional<Author> findByNameIgnoreCase(String name);
}
