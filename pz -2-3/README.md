# Практичне заняття 2.3 — книгарня в PostgreSQL + пагінація і сортування (Bookforhire)

Власна сутність **`Book`** перенесена з пам'яті в **PostgreSQL**: `@Entity`, репозиторій на
`JpaRepository` за тим самим доменним інтерфейсом (DIP), схема й стартові дані — міграціями
**Liquibase**, `ddl-auto: validate`. Додано **пагінований і сортований** перелік (`PageDto`),
фільтр за жанром, а також оглядово — **SQL-view** і **збережену функцію**.

Стек: Spring Boot 3.4.13, Java 21, Maven, PostgreSQL 16 (Docker), Liquibase, Testcontainers.
Проєкт — продовження `pz-1-5` (CRUD + валідація + глобальна обробка помилок + тести).

## Відповідність крокам завдання

| Крок | Що зроблено | Де |
|---|---|---|
| 1. Залежності й БД | `spring-boot-starter-data-jpa`, `postgresql`, `liquibase-core`; для тестів `spring-boot-testcontainers`, `testcontainers:junit-jupiter`, `testcontainers:postgresql`. PostgreSQL у Docker (`postgres:16-alpine`) | `pom.xml`, `docker-compose.yml` |
| 2. Сутність → `@Entity` | `@Entity @Table("books")`, `@Id @GeneratedValue(IDENTITY)`. Поле `year` → колонка `publish_year` (YEAR — ключове слово SQL). Доменний контракт (поля, гетери/сетери) не змінився | `domain/Book.java` |
| 3. Репозиторій на `JpaRepository` (DIP) | `BookJpaRepository extends JpaRepository<Book, Long>` + адаптер `JpaBookRepositoryAdapter implements BookRepository` з `@Primary`; стара `InMemoryBookRepository` під `@Profile("inmemory")` | `repository/jpa/`, `repository/` |
| 4. Міграції Liquibase | `001` — `createTable books` (+ індекс за жанром); `002` — 20 книг; `003` — ще 5 книг **окремим** changeSet'ом; `RESTART WITH` зсуває лічильник id. `ddl-auto: validate` | `resources/db/changelog/` |
| 5. Пагінація і сортування | `GET /api/books/page?page=&size=&sort=` → `PageDto<BookCardDto>` (`content`, `page`, `size`, `totalElements`, `totalPages`). Старий `GET /api/books` лишився для сумісності | `web/BookController.java`, `web/dto/PageDto.java`, `service/BookServiceImpl.java` |
| 6. Фільтр за полем | похідні методи `findByGenreIgnoreCase(genre, Pageable)` / `(genre, Sort)`; `?genre=` працює разом із пагінацією | `repository/jpa/BookJpaRepository.java` |
| 7. Тести з Testcontainers | спільний singleton-контейнер у `AbstractIntegrationTest` (`static PostgreSQLContainer` + `@DynamicPropertySource`); тести автономні (`@BeforeEach deleteAll`, кожен сам готує дані); тест пагінації на 25 записах | `src/test/` |
| 8. VIEW і функція (оглядово) | міграція `004`: view `books_discounted` (ціна < 200) і функція `count_books_by_author(text)`; читаються нативними `@Query` | `004-view-and-function.yaml`, `GET /api/books/discounted`, `GET /api/books/count?author=` |

### Що змінилось, а що — ні (DIP)

- **Змінилось:** реалізація сховища (новий JPA-адаптер), сутність отримала JPA-анотації,
  з'явились міграції.
- **Не змінилось:** CRUD-методи сервісу й контролера, DTO, маппер, валідація, обробка помилок —
  вони залежать від інтерфейсу `BookRepository`, а не від реалізації. Нове в сервісі та
  контролері — лише нові можливості заняття (пагінація, view, функція).
- Повернутися до пам'яті без жодної зміни коду:
  `./mvnw spring-boot:run -Dspring-boot.run.profiles=inmemory`.

## Ендпоінти

| Метод | Шлях | Що робить |
|---|---|---|
| `GET` | `/api/books` | весь перелік карток (без пагінації), фільтр `?genre=` |
| `GET` | `/api/books/page` | **сторінка** карток: `?page=0&size=20&sort=price,desc&genre=Проза` |
| `GET` | `/api/books/{id}` | одна книга (`404`, якщо немає) |
| `POST` | `/api/books` | створити (`201` / `400`) |
| `PUT` | `/api/books/{id}` | оновити (`200` / `404` / `400`) |
| `DELETE` | `/api/books/{id}` | видалити (`204` / `404`) |
| `GET` | `/api/books/discounted` | книги зі знижкою — читання **VIEW** `books_discounted` |
| `GET` | `/api/books/count?author=` | кількість книг автора — **збережена функція** `count_books_by_author` |

Параметри пагінації (збирає Spring Data у `Pageable`): `page` — номер з 0 (типово 0),
`size` — розмір (типово 20, максимум 100), `sort=поле,asc|desc` (можна кілька `sort`).
Поля для сортування: `id`, `title`, `author`, `price`, `year`, `genre`. Неіснуюче поле → `400`.

## Стартові дані

25 книг української класики (Шевченко, Франко, Леся Українка, Коцюбинський, Костенко…),
5 жанрів, ціни 110–290 грн, обкладинки в `static/covers/`. З типовим `size=20` перелік
має **2 сторінки**, з `size=10` — **3**.

## Liquibase: що буде, якщо змінити вже застосований changeSet

Liquibase для кожного застосованого changeSet'а записує в таблицю `DATABASECHANGELOG`
його **контрольну суму** (MD5 вмісту, колонка `md5sum`). При кожному старті він заново
обчислює суми й звіряє з журналом. Якщо змінити, наприклад, `002-seed-books.yaml` після того,
як він уже відпрацював, суми не збіжуться, і застосунок **не стартує** з помилкою на кшталт:

```
liquibase.exception.ValidationFailedException: Validation Failed:
     1 changesets check sum
          db/changelog/changes/002-seed-books.yaml::002-seed-books::bookforhire was: 9:... but is now: 9:...
```

**Чому так:** застосований changeSet уже змінив базу. Якби Liquibase мовчки прийняв нову
версію файлу, на різних середовищах (у мене, на CI, у проді) схема й дані розійшлися б.
Тому застосовані зміни **не редагують**, а лише **додають нові**. Саме так у проєкті додано
книги 21–25: окремим changeSet'ом `003-seed-more-books`, а не правкою `002`. (Для локальної
розробки можна просто скинути базу: `docker compose down -v`.)

## Тести

| Рівень | Клас | БД | Тестів |
|---|---|---|---|
| Unit | `BookServiceImplTest` (Mockito) | — | 13 |
| Unit | `BookMapperTest` | — | 3 |
| Unit | `InMemoryBookRepositoryTest` | — | 8 |
| Зріз веб-шару | `BookControllerTest` (`@WebMvcTest` + `MockMvc`) | — | 19 |
| Інтеграційний | `BookApiIntegrationTest` (наскрізний: CRUD, пагінація, сортування, фільтр, view, функція, помилки) | Postgres | 14 |
| Інтеграційний | `BookRepositoryIntegrationTest` (JPA-адаптер напряму) | Postgres | 7 |
| Інтеграційний | `LiquibaseMigrationIntegrationTest` (журнал змін, колонки, view, функція) | Postgres | 4 |
| Smoke | `BookforhireApplicationTests` | Postgres | 1 |

Інтеграційні тести ділять **один** контейнер і **один** контекст Spring (спільний базовий клас).
Кожен тест чистить таблицю й сам створює свої дані — не залежить від стартових книг і від
порядку запуску.

## Запуск

Потрібні **Java 21** і запущений **Docker** (Docker Desktop / Rancher Desktop) — і для
застосунку, і для тестів.

```bash
docker compose up -d          # підняти PostgreSQL
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run → http://localhost:8080
./mvnw test                   # Windows: mvnw.cmd test (Testcontainers сам підніме Postgres)
```

### Запуск з IntelliJ IDEA (без терміналу)

У папці `.run/` лежать готові конфігурації — IntelliJ підхоплює їх сам (список біля кнопки ▶):

| Конфігурація | Що робить |
|---|---|
| **Bookforhire (PostgreSQL)** | спершу виконує `docker compose up -d --wait` (чекає, поки БД стане healthy), потім запускає застосунок на :8080 |
| **Bookforhire (inmemory)** | запуск без БД і Docker: профіль `inmemory`, порт :8081 |
| **All tests** | усі 69 тестів (інтеграційним потрібен запущений Docker Desktop) |
| **docker compose up / down** | підняти / зупинити контейнер `bookforhire-postgres` (дані в томі зберігаються) |

Перевірено 09.12.2026 на Docker Desktop 4.102: застосунок з PostgreSQL (25 книг від Liquibase,
POST → id 26), **69/69 тестів** зелені.

Перевірити, що схему й дані створив Liquibase:
```bash
docker exec -it bookforhire-postgres psql -U bookforhire -d bookforhire \
  -c "SELECT id, author, filename FROM databasechangelog ORDER BY orderexecuted;"
docker exec -it bookforhire-postgres psql -U bookforhire -d bookforhire -c "\dt"
```

Перевірка «з нуля»: `docker compose down -v && docker compose up -d`, потім знову запустити
застосунок — Liquibase створить таблицю, view, функцію й 25 книг сам.

Ryuk (прибиральник контейнерів Testcontainers) вимкнено в `pom.xml`, як в еталоні: після
аварійного завершення тестів контейнери, можливо, доведеться прибрати вручну
(`docker ps -a`, `docker rm -f <id>`).

Папки `pz -2-3` і `pz 2-5` мають **окремі томи** з даними (Docker додає до імені тому назву
папки), але **однакове ім'я контейнера** `bookforhire-postgres`. Тому перед запуском іншого
завдання зупиніть контейнер цього: `docker compose down` (або конфігурація «docker compose down»).

Приклади всіх запитів, зокрема **дві різні сторінки переліку**, — у [`requests.md`](./requests.md).
