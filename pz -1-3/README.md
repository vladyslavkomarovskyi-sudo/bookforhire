# Практичне заняття 1.3 — CRUD власної сутності (Bookforhire)

Власна предметна область — **книгарня**, сутність **`Book`** (книга), а не товари еталона.
Стек: Spring Boot 3.4.13, Java 21, Maven.

## Сутність `Book`

| Поле | Тип | Призначення |
|---|---|---|
| `id` | `Long` | призначає сервер |
| `title` | `String` | назва |
| `author` | `String` | автор |
| `price` | `BigDecimal` | ціна |
| `year` | `Integer` | рік видання |
| `genre` | `String` | жанр — **поле для фільтра** |
| `coverUrl` | `String` | обкладинка (для картки) |
| `description` | `String` | опис (для сторінки книги) |

## П'ять ендпоінтів

| Метод | Шлях | Що робить | Коди |
|---|---|---|---|
| `GET` | `/api/books` | перелік (картки), фільтр `?genre=` | `200` |
| `GET` | `/api/books/{id}` | одна книга з деталями | `200` / `404` |
| `POST` | `/api/books` | створити книгу | `201` / `400` |
| `PUT` | `/api/books/{id}` | оновити книгу | `200` / `404` / `400` |
| `DELETE` | `/api/books/{id}` | видалити книгу | `204` / `404` |

## Відповідність крокам завдання

| Крок | Що зроблено | Файл |
|---|---|---|
| 1. Доменна модель | `Book`: 7 власних полів + `id`, без Spring-анотацій, конструктори, гетери/сетери | `domain/Book.java` |
| 2. DTO (`record`) | картка `BookCardDto` (id, title, author, price, coverUrl), деталі `BookDetailDto` (усі поля), вхідний `BookRequest` **без `id`** | `web/dto/` |
| 3. Репозиторій | інтерфейс `BookRepository` (`findAll`, `findById`, `save`, `deleteById` + `findByGenre`) і `InMemoryBookRepository` на `ConcurrentHashMap` + `AtomicLong` | `repository/` |
| 4. Сидер | `BookSeeder` (`ApplicationRunner`, `@Component`) додає 5 українських класичних книг у коді | `config/BookSeeder.java` |
| 5. Маппер | `BookMapper` (`@Component`): `toCard`, `toDetail`, `toDomain` (id не встановлює) | `service/mapper/BookMapper.java` |
| 6. Сервіс | інтерфейс `BookService` + `BookServiceImpl` (залежить від інтерфейсу репозиторію й маппера через конструктор); неіснуючий id → `BookNotFoundException` з `@ResponseStatus(NOT_FOUND)` | `service/`, `exception/` |
| 7. Контролер | `BookController`, `@RequestMapping("/api/books")`, 5 методів; `POST` → `201` (`@ResponseStatus`), `DELETE` → `204` (`ResponseEntity`); тіло через `@RequestBody` | `web/BookController.java` |
| 8. Перевірка curl | приклади на всі операції | [`requests.md`](./requests.md) |

### Самостійна робота

1. **CRUD завершено.** Усі 5 ендпоінтів працюють.
2. **Фільтр за полем:** `GET /api/books?genre=Проза` через `@RequestParam(required = false)`.
   Порівняння без урахування регістру; без параметра повертається весь перелік.
3. **Базова валідація** (за бажанням, задаток до 1.4). Залежність `spring-boot-starter-validation`,
   правила в `BookRequest` (`@NotBlank` на назву, автора й жанр, `@NotNull` + `@Positive` на ціну,
   `@Positive` на рік) і `@Valid` у контролері. Запит, що порушує валідацію, — у `requests.md`
   (пункт 9), відповідь `400`.

## Тести

`src/test/.../web/BookControllerTest.java` (`@SpringBootTest` + `MockMvc`, 10 сценаріїв):
перелік, фільтр, одна книга, `404` для неіснуючої, створення (`201`), оновлення (`200` / `404`),
видалення (`204` / `404`), невалідне тіло (`400`, книга не зберігається).

## Запуск

> ⚠️ Запускайте під **Java 21**.

```bash
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run → http://localhost:8080
./mvnw test                   # Windows: mvnw.cmd test
```

Якщо порт 8080 зайнятий: `./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8081`.
