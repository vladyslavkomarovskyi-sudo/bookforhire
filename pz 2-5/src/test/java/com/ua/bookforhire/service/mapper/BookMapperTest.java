package com.ua.bookforhire.service.mapper;

import com.ua.bookforhire.domain.Author;
import com.ua.bookforhire.domain.Book;
import com.ua.bookforhire.web.dto.BookCardDto;
import com.ua.bookforhire.web.dto.BookDetailDto;
import com.ua.bookforhire.web.dto.BookRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** Модульний тест маппера: чистий JUnit, без Spring і без mock-ів. */
class BookMapperTest {

    private final BookMapper mapper = new BookMapper();

    private final Author shevchenko = new Author(1L, "Тарас Шевченко");

    private final Book book = new Book(1L, "Кобзар", shevchenko, new BigDecimal("250.00"),
            1840, "/covers/kobzar.jpg", "Збірка поетичних творів.", "Поезія");

    @Test
    void toCard_takesAuthorNameFromRelation() {
        BookCardDto card = mapper.toCard(book);

        assertThat(card).isEqualTo(new BookCardDto(1L, "Кобзар", "Тарас Шевченко",
                new BigDecimal("250.00"), "/covers/kobzar.jpg"));
    }

    @Test
    void toDetail_copiesAllFields() {
        BookDetailDto detail = mapper.toDetail(book);

        assertThat(detail).isEqualTo(new BookDetailDto(1L, "Кобзар", "Тарас Шевченко",
                new BigDecimal("250.00"), 1840, "/covers/kobzar.jpg",
                "Збірка поетичних творів.", "Поезія"));
    }

    @Test
    void toDomain_usesGivenAuthorAndLeavesIdEmpty() {
        Author lesia = new Author(5L, "Леся Українка");
        BookRequest request = new BookRequest("Лісова пісня", "Леся Українка",
                new BigDecimal("160.00"), 1911, "Драма", "/covers/lisova-pisnia.jpg", "Драма-феєрія.");

        Book result = mapper.toDomain(request, lesia);

        assertThat(result.getId()).isNull();
        assertThat(result.getAuthor()).isSameAs(lesia);
        assertThat(result.getTitle()).isEqualTo("Лісова пісня");
        assertThat(result.getPrice()).isEqualByComparingTo("160");
        assertThat(result.getYear()).isEqualTo(1911);
        assertThat(result.getGenre()).isEqualTo("Драма");
        assertThat(result.getCoverUrl()).isEqualTo("/covers/lisova-pisnia.jpg");
        assertThat(result.getDescription()).isEqualTo("Драма-феєрія.");
    }
}
