package com.ua.bookforhire.web;

import com.ua.bookforhire.service.BookService;
import com.ua.bookforhire.web.dto.BookCardDto;
import com.ua.bookforhire.web.dto.BookDetailDto;
import com.ua.bookforhire.web.dto.BookRequest;
import com.ua.bookforhire.web.dto.PageDto;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/books")
public class BookController {

    private final BookService bookService;

    public BookController(BookService bookService) {
        this.bookService = bookService;
    }

    /** Повний перелік без пагінації — лишився для сумісності з Модулем 1. */
    @GetMapping
    public List<BookCardDto> list(@RequestParam(required = false) String genre) {
        return bookService.findAll(genre);
    }

    /**
     * Пагінований і сортований перелік.
     * Spring сам збирає Pageable з параметрів: ?page=0&size=20&sort=price,desc
     * (page — з 0, типово 0; size — типово 20; sort можна повторювати для кількох полів).
     */
    @GetMapping("/page")
    public PageDto<BookCardDto> page(@RequestParam(required = false) String genre, Pageable pageable) {
        return bookService.findPage(genre, pageable);
    }

    /** Книги зі знижкою — читання SQL-view books_discounted. */
    @GetMapping("/discounted")
    public List<BookCardDto> discounted() {
        return bookService.findDiscounted();
    }

    /** Кількість книг автора — рахує збережена функція в БД. */
    @GetMapping("/count")
    public long countByAuthor(@RequestParam String author) {
        return bookService.countByAuthor(author);
    }

    @GetMapping("/{id}")
    public BookDetailDto getOne(@PathVariable Long id) {
        return bookService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)                 // 201
    public BookDetailDto create(@Valid @RequestBody BookRequest request) {
        return bookService.create(request);              // невалідне тіло → 400
    }

    @PutMapping("/{id}")
    public BookDetailDto update(@PathVariable Long id, @Valid @RequestBody BookRequest request) {
        return bookService.update(id, request);          // 200, 404 якщо немає, 400 якщо невалідне
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        bookService.delete(id);
        return ResponseEntity.noContent().build();       // 204
    }
}
