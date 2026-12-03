package com.ua.bookforhire.web.dto;

import java.util.List;

/**
 * Єдиний формат тіла помилки для всього API.
 *
 * @param status  HTTP-код (404, 400 ...)
 * @param error   коротка назва коду ("Not Found", "Bad Request")
 * @param message зрозумілий опис проблеми
 * @param details перелік конкретних проблем (напр. помилки валідації полів); порожній, якщо немає
 */
public record ErrorResponse(int status, String error, String message, List<String> details) {
}
