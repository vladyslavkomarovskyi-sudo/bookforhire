package com.ua.bookforhire.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/**
 * Вхідний DTO для створення та оновлення книги.
 * Без id: його призначає сервер (POST) або він береться зі шляху (PUT).
 * Правила валідації (самостійна робота 1.3) спрацьовують завдяки @Valid у контролері; порушення → 400.
 */
public record BookRequest(
        @NotBlank(message = "назва обов'язкова") String title,
        @NotBlank(message = "автор обов'язковий") String author,
        @NotNull(message = "ціна обов'язкова")
        @Positive(message = "ціна має бути додатною") BigDecimal price,
        @Positive(message = "рік має бути додатним") Integer year,
        @NotBlank(message = "жанр обов'язковий") String genre,
        String coverUrl,
        String description
) {
}
