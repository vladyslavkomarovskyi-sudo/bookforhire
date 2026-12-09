package com.ua.bookforhire.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/**
 * Книга — JPA-сутність (заняття 2.3).
 *
 * Анотації лише описують відображення на таблицю books; доменний контракт
 * (поля, конструктори, гетери/сетери) не змінився, тому сервіс і контролер лишились тими самими.
 * Схему таблиці створює Liquibase (001-create-books.yaml), Hibernate її лише перевіряє (validate).
 */
@Entity
@Table(name = "books")
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)   // id генерує сама БД (IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String author;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal price;

    @Column(name = "publish_year")                       // YEAR — ключове слово SQL
    private Integer year;

    @Column(name = "cover_url")
    private String coverUrl;       // обкладинка (для картки)

    @Column(length = 2000)
    private String description;    // опис (для сторінки книги)

    private String genre;

    /** Конструктор без аргументів обов'язковий для JPA. */
    public Book() {
    }

    public Book(Long id, String title, String author, BigDecimal price,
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

    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }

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
