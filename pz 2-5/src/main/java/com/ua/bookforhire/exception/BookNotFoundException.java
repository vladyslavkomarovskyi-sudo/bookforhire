package com.ua.bookforhire.exception;

/**
 * Книгу не знайдено. Статус 404 і тіло відповіді формує GlobalExceptionHandler,
 * тому @ResponseStatus тут більше не потрібен.
 */
public class BookNotFoundException extends RuntimeException {
    public BookNotFoundException(Long id) {
        super("Книгу з id=" + id + " не знайдено");
    }
}
