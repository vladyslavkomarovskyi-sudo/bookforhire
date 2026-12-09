package com.ua.bookforhire.repository.jpa;

import com.ua.bookforhire.domain.Author;
import com.ua.bookforhire.repository.AuthorRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** Адаптер доменного AuthorRepository до Spring Data. */
@Repository
public class JpaAuthorRepositoryAdapter implements AuthorRepository {

    private final AuthorJpaRepository jpa;

    public JpaAuthorRepositoryAdapter(AuthorJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Author> findByName(String name) {
        return jpa.findByNameIgnoreCase(name.trim());
    }

    @Override
    public Author save(Author author) {
        return jpa.save(author);
    }

    @Override
    public void deleteAll() {
        jpa.deleteAllInBatch();
    }
}
