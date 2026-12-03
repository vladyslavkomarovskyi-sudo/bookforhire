package com.ua.bookforhire.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/**
 * Книга — JPA-сутність.
 *
 * На 2.5 автор став окремою сутністю: поле author — зв'язок @ManyToOne на таблицю authors
 * (колонка author_id). Завантажується ЛІНИВО (LAZY): поки код не читає автора, його рядок
 * не тягнеться з БД. Саме тому наївний перелік із читанням автора дає N+1 запитів —
 * у репозиторії це прибрано через @EntityGraph / JOIN FETCH.
 *
 * Колонка search_vector (повнотекстовий пошук) навмисно НЕ мапиться: її веде тригер у БД.
 */
@Entity
@Table(name = "books")
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private Author author;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal price;

    @Column(name = "publish_year")                       // YEAR — ключове слово SQL
    private Integer year;

    @Column(name = "cover_url")
    private String coverUrl;

    @Column(length = 2000)
    private String description;

    private String genre;

    /** Конструктор без аргументів обов'язковий для JPA. */
    public Book() {
    }

    public Book(Long id, String title, Author author, BigDecimal price,
                Integer year, String coverUrl, String description, String genre) {
        this.id = id;
        this.title = title;
        this.author = author;
        this.price = price;
        this.year = year;
        this.coverUrl = coverUrl;
        this.description = description;
        this.genre = genre;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public Author getAuthor() { return author; }
    public void setAuthor(Author author) { this.author = author; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public Integer getYear() { return year; }
    public void setYear(Integer year) { this.year = year; }

    public String getCoverUrl() { return coverUrl; }
    public void setCoverUrl(String coverUrl) { this.coverUrl = coverUrl; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getGenre() { return genre; }
    public void setGenre(String genre) { this.genre = genre; }
}
