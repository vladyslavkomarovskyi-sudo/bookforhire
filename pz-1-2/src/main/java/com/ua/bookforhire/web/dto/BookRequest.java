package com.ua.bookforhire.web.dto;

import java.math.BigDecimal;

/**
 * Вхідний DTO для створення та оновлення книги.
 * Без id: його призначає сервер (POST) або він береться зі шляху (PUT).
 */
public record BookRequest(
        String title, String author, BigDecimal price,
        Integer year, String genre, String coverUrl, String description
) {
}
