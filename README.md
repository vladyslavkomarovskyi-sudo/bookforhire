# Bookforhire — навчальна книгарня на Spring Boot

Кожне практичне завдання — окремий самостійний Maven-проєкт у власній папці.
Стек: Spring Boot 3.4.13, Java 21, Maven.

| Папка | Заняття | Що зроблено |
|---|---|---|
| [`pz-1-1`](./pz-1-1) | 1.1 — перші ендпоінти | `GET /api/books`, `GET /api/books/{id}`, 404, сидер на 5 книг |
| [`pz-1-2`](./pz-1-2) | 1.2 — повний CRUD | `POST` (201), `PUT` (200), `DELETE` (204), фільтр `?genre=`, `BookRequest` |
| [`pz -1-3`](./pz%20-1-3) | 1.3 — CRUD власної сутності (практичне) | `Book`: 5 ендпоінтів, шари з інтерфейсами, DTO, сидер, фільтр `?genre=`, базова валідація (400) |
| [`pz -1-5`](./pz%20-1-5) | 1.5 — тести та обробка помилок | валідація (400), `@RestControllerAdvice` + `ErrorResponse`, unit- (Mockito), slice- (`@WebMvcTest`) і наскрізні тести, звіт про покриття |
| [`pz -2-3`](./pz%20-2-3) | 2.3 — PostgreSQL + пагінація (практичне) | `@Entity` + JPA-адаптер (DIP), Liquibase (схема + 25 книг), `GET /api/books/page` з `PageDto`, фільтр, VIEW і функція, Testcontainers |
| [`pz 2-5`](./pz%202-5) | 2.5 — складні запити й пошук (практичне) | `Author` (`@ManyToOne`), повнотекстовий пошук (`tsvector` + GIN + тригер, `/search`), фільтр за жанром і автором, `@DataJpaTest` + Testcontainers, N+1 → `@EntityGraph` / `JOIN FETCH` |

## Запуск будь-якого завдання

```bash
cd pz-1-2
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

Сервер — на `http://localhost:8080`. Приклади запитів — у файлі `requests.md` кожної папки.

### Завдання Модуля 2 (PostgreSQL)

Потрібен запущений **Docker Desktop**. Спершу підніміть БД у папці завдання — `docker compose up -d`,
потім запускайте застосунок і тести (`mvnw.cmd test`; Testcontainers сам підніме тестову БД).

У `pz -2-3` і `pz 2-5` є готові конфігурації IntelliJ у папці `.run/`:
**Bookforhire (PostgreSQL)** (сам виконує `docker compose up`), **All tests**, **docker compose up / down**.
Обидва завдання використовують контейнер з однаковим іменем `bookforhire-postgres`, тому перед
перемиканням зупиніть БД попереднього завдання: `docker compose down`.
