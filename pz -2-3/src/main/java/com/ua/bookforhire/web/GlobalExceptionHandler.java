package com.ua.bookforhire.web;

import com.ua.bookforhire.exception.BookNotFoundException;
import com.ua.bookforhire.web.dto.ErrorResponse;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

/**
 * Глобальна обробка помилок: усі контролери повертають помилки
 * в єдиному форматі ErrorResponse.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** Книгу не знайдено → 404. */
    @ExceptionHandler(BookNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleNotFound(BookNotFoundException ex) {
        return new ErrorResponse(404, "Not Found", ex.getMessage(), List.of());
    }

    /** Тіло запиту не пройшло @Valid → 400 з переліком проблем. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleValidation(MethodArgumentNotValidException ex) {
        List<String> details = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .sorted()
                .toList();
        return new ErrorResponse(400, "Bad Request", "Помилка валідації", details);
    }

    /** Тіло запиту не є коректним JSON (або поле має не той тип) → 400. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleUnreadable(HttpMessageNotReadableException ex) {
        return new ErrorResponse(400, "Bad Request", "Некоректне тіло запиту (очікується JSON книги)", List.of());
    }

    /** Параметр має не той тип, напр. /api/books/abc → 400. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return new ErrorResponse(400, "Bad Request",
                "Параметр '" + ex.getName() + "' має некоректне значення: " + ex.getValue(), List.of());
    }

    /** Немає обов'язкового параметра, напр. /api/books/count без ?author= → 400. */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleMissingParam(MissingServletRequestParameterException ex) {
        return new ErrorResponse(400, "Bad Request",
                "Відсутній обов'язковий параметр '" + ex.getParameterName() + "'", List.of());
    }

    /** Сортування за неіснуючим полем, напр. ?sort=foo → 400 замість 500. */
    @ExceptionHandler({PropertyReferenceException.class, InvalidDataAccessApiUsageException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleBadSort(RuntimeException ex) {
        return new ErrorResponse(400, "Bad Request",
                "Некоректний параметр сортування або пагінації", List.of(ex.getMessage()));
    }
}
