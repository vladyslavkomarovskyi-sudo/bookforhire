package com.ua.bookforhire.web.dto;

import java.util.List;

/**
 * Вузький DTO сторінки переліку замість Spring-типу Page цілком
 * (у Page багато службових полів — клієнту потрібні лише ці).
 *
 * @param content       елементи поточної сторінки
 * @param page          номер сторінки (з 0)
 * @param size          розмір сторінки
 * @param totalElements скільки всього записів (з урахуванням фільтра)
 * @param totalPages    скільки всього сторінок
 */
public record PageDto<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
}
