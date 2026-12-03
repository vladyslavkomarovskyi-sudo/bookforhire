package com.ua.bookforhire.service.mapper;

import com.ua.bookforhire.domain.Author;
import com.ua.bookforhire.domain.Book;
import com.ua.bookforhire.web.dto.BookCardDto;
import com.ua.bookforhire.web.dto.BookDetailDto;
import com.ua.bookforhire.web.dto.BookRequest;
import org.springframework.stereotype.Component;

/**
 * Мапінг між сутністю і DTO. Контракт API не змінився: назовні автор — це просто ім'я (рядок),
 * хоча в БД це окрема сутність. Читання {@code b.getAuthor().getName()} — саме те місце,
 * де без @EntityGraph виникав би N+1.
 */
@Component
public class BookMapper {

    public BookCardDto toCard(Book b) {
        return new BookCardDto(b.getId(), b.getTitle(), authorName(b),
                b.getPrice(), b.getCoverUrl());
    }

    public BookDetailDto toDetail(Book b) {
        return new BookDetailDto(b.getId(), b.getTitle(), authorName(b), b.getPrice(),
                b.getYear(), b.getCoverUrl(), b.getDescription(), b.getGenre());
    }

    /** Вхідний DTO → сутність. Автора (вже знайденого чи створеного) передає сервіс; id тут не ставимо. */
    public Book toDomain(BookRequest r, Author author) {
        Book b = new Book();
        b.setTitle(r.title());
        b.setAuthor(author);
        b.setPrice(r.price());
        b.setYear(r.year());
        b.setGenre(r.genre());
        b.setCoverUrl(r.coverUrl());
        b.setDescription(r.description());
        return b;
    }

    private static String authorName(Book b) {
        return b.getAuthor() == null ? null : b.getAuthor().getName();
    }
}
