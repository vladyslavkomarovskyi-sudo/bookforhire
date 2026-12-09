# Практичне заняття 2.5 — складні запити, пагінація і повнотекстовий пошук (Bookforhire)

Продовження `pz-2-3` (книгарня на PostgreSQL + Liquibase + пагінація). Каталог доведено до
повного вигляду: **пагінація + сортування**, **повнотекстовий пошук** PostgreSQL (`tsvector`,
`tsquery`, `@@`, `ts_rank`, GIN-індекс, тригер), **фільтр** за жанром і автором, тести шару
репозиторію на **`@DataJpaTest` проти реального PostgreSQL** (Testcontainers). Самостійна:
**N+1** показано й прибрано (`@EntityGraph` / `JOIN FETCH`), є тест **релевантності**.

Стек: Spring Boot 3.4.13, Java 21, Maven, PostgreSQL 16 (Docker), Liquibase, Testcontainers.

## Що змінилося порівняно з 2.3

**Автор став окремою сутністю.** Як у прикладі завдання (`Book` із полем-зв'язком `author`):
`Author` (`authors`) і `Book.author` — `@ManyToOne(fetch = LAZY)` через колонку `author_id`.
Без зв'язку немає й N+1, тож саме це робить самостійну змістовною.

- Перехід зроблено **новою міграцією `005-extract-authors`** — і схеми, і даних: 18 унікальних
  авторів переносяться з текстової колонки в таблицю `authors`, книгам проставляється
  `author_id`, і лише потім стара колонка видаляється. 25 книг із 2.3 нікуди не зникають.
  Уже застосовані `001`–`004` не змінено (контрольні суми). View і функцію з 2.3 перестворено
  під нову схему.
- **Контракт API не змінився:** у JSON `author` — як і раніше рядок з ім'ям. При `POST`/`PUT`
  сервіс знаходить автора за іменем (без урахування регістру) або створює нового.
- In-memory реалізацію з Модуля 1 прибрано: зв'язки й FTS — суто можливості БД.

## Відповідність крокам завдання

| Крок | Що зроблено | Де |
|---|---|---|
| 1. Пагінація і сортування | `GET /api/books/page?page=&size=&sort=` → `PageDto` (`content`, `page`, `size`, `totalElements`, `totalPages`) | `BookController.page`, `web/dto/PageDto.java` |
| 2. Міграція FTS | **новий** changeSet `006-full-text-search`: колонка `search_vector tsvector`, функція-тригер `BEFORE INSERT OR UPDATE` (назва — вага A, автор — B, опис — C), початкове заповнення, **GIN-індекс**. Конфігурація `'simple'`. `search_vector` НЕ мапиться в `@Entity` | `db/changelog/changes/006-full-text-search.yaml` |
| 3. Ендпоінт `/search` | нативний запит: `search_vector @@ plainto_tsquery('simple', :q)`, `ORDER BY ts_rank(...) DESC, id`; ендпоінт оголошено перед `/{id}`; ланцюг репозиторій → адаптер → сервіс → контролер | `BookJpaRepository.searchIds`, `JpaBookRepositoryAdapter.search`, `GET /api/books/search?q=` |
| 4. Фільтр | JPQL `@Query` з **опційними** параметрами `(CAST(:p AS string) IS NULL OR ...)`; шаблон `%...%` будує адаптер. `?genre=` — точний жанр, `?author=` — частина імені; комбінуються з пагінацією | `BookJpaRepository.filterPage` |
| 5. `@DataJpaTest` + Testcontainers | `@DataJpaTest` + `@AutoConfigureTestDatabase(replace = NONE)` + `@Testcontainers` + `@Container @ServiceConnection PostgreSQLContainer("postgres:16-alpine")`; тести автономні (транзакція відкочується, кожен сам готує дані через `TestEntityManager`) | `src/test/.../repository/BookRepositoryDataJpaTest.java` |

## Повнотекстовий пошук: як це працює

```
POST/PUT книги ──► тригер books_search_vector_trg ──► search_vector = A(назва) || B(автор) || C(опис)
                                                            │  (GIN-індекс: слово → рядки)
GET /api/books/search?q=Іван Франко
   ──► plainto_tsquery('simple', 'Іван Франко')  =  'іван' & 'франко'
   ──► WHERE search_vector @@ tsquery   ORDER BY ts_rank DESC
```

- **Шукає за словом, а не підрядком:** `Кобзар` знаходить «Кобзар», а `Кобз` — нічого
  (на відміну від `LIKE '%Кобз%'`).
- **Кілька слів звужують результат:** `Іван` — 9 книг (Франко, Багряний, Котляревський,
  Нечуй-Левицький), `Іван Франко` — лише 4.
- **Ранжування:** збіг у назві (вага A) вище за збіг в описі (вага C).
- **Чому нативний SQL:** у JPQL немає операторів `@@`, `tsvector`, `ts_rank`.
- **Чому два кроки:** нативний запит повертає лише `id` у порядку релевантності, а книги з
  авторами дістає `findAllByIdIn` з `@EntityGraph` — інакше результати пошуку дали б N+1.
  Варіант «як у скелеті завдання» (`searchFullText`, одразу `SELECT * FROM books`) теж є в
  репозиторії; тест перевіряє, що порядок однаковий.
- Обмеження: якщо перейменувати автора, вектори його книг оновляться лише при наступній
  зміні книги (тригер висить на `books`).

## Самостійна робота

### 1. N+1: показати і прибрати

`Book.author` — LAZY. Наївний перелік (`findAllByOrderByIdAsc`) робить **1** запит по `books`,
а коли маппер читає `book.getAuthor().getName()` — ще **по одному** `SELECT ... FROM authors
WHERE id = ?` на кожну книгу: **1 + N**.

Виправлено двома способами (обидва є в `BookJpaRepository`):
- **`@EntityGraph(attributePaths = "author")`** на `findAll(Pageable)`, `findAll(Sort)`,
  `findById`, `findByGenreIgnoreCase`, `findAllByIdIn` — Spring Data додає `LEFT JOIN authors`;
- **`JOIN FETCH b.author`** у JPQL фільтра `filterPage` (з окремим `countQuery` без FETCH).

**Доказ — тестом, що рахує SQL-запити** (статистика Hibernate) у `BookRepositoryDataJpaTest`:

| Тест | Запитів на 5 книг 5 авторів |
|---|---|
| `nPlusOne_naiveListLoadsEveryAuthorWithSeparateQuery` | **6** (1 + 5) |
| `entityGraph_loadsAuthorsTogetherWithBooks_singleQuery` | **1** |
| `joinFetch_filterPageAlsoHasNoNPlusOne` | **1** |
| `search_usesTwoQueriesRegardlessOfResultSize` | **2** (id за релевантністю + книги з авторами) |

**Доказ — у логах.** `@DataJpaTest` друкує SQL у вивід тестів. Для застосунку є профіль `sqllog`:
```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=sqllog
curl "http://localhost:8080/api/books/page?size=5"
```
У лозі — **один** запит із `left join authors`:
```sql
select b1_0.id, a1_0.id, a1_0.name, b1_0.cover_url, ... from books b1_0
  left join authors a1_0 on a1_0.id = b1_0.author_id offset ? rows fetch first ? rows only
```
Без `@EntityGraph` було б: `select ... from books b1_0 ...`, а слідом п'ять разів
`select a1_0.id, a1_0.name from authors a1_0 where a1_0.id=?`.

### 2. Тест релевантності

`search_ranksTitleMatchAboveDescriptionMatch`: книга, де слово «Мойсей» у **назві**, має бути
вище за книгу, де воно лише в **описі**, навіть якщо друга створена раніше (менший `id`).
Те саме наскрізно — `BookApiIntegrationTest.search_findsByWordAndRanksTitleMatchFirst`.

### 3. requests.md

Дві сторінки переліку, пошук за словом і кількома словами, фільтр за жанром і автором — у
[`requests.md`](./requests.md).

## Тести

| Рівень | Клас | БД | Тестів |
|---|---|---|---|
| Unit (Mockito) | `BookServiceImplTest` | — | 13 |
| Unit | `BookMapperTest` | — | 3 |
| Зріз веб-шару | `BookControllerTest` (`@WebMvcTest`) | — | 21 |
| **Зріз JPA** | **`BookRepositoryDataJpaTest` (`@DataJpaTest`)** | Postgres (свій контейнер) | 18 |
| Наскрізний | `BookApiIntegrationTest` (`@SpringBootTest`) | Postgres | 14 |
| Міграції | `LiquibaseMigrationIntegrationTest` | Postgres | 6 |
| Smoke | `BookforhireApplicationTests` | Postgres | 1 |

`@DataJpaTest` піднімає лише JPA-шар (сутності, репозиторії Spring Data, Liquibase), без веб-шару
й сервісів, тому тести запитів швидкі. Вбудовану БД вимкнено (`replace = NONE`) — запити
(`@@`, `ts_rank`, `JOIN FETCH`, view, функція) перевіряються на справжньому PostgreSQL.

## Запуск

Потрібні **Java 21** і запущений **Docker**.

```bash
docker compose up -d          # PostgreSQL (свій том; Liquibase застосує міграції 001–006 з нуля)
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
./mvnw test                   # Windows: mvnw.cmd test
```

### Запуск з IntelliJ IDEA (без терміналу)

У папці `.run/` лежать готові конфігурації — IntelliJ підхоплює їх сам (список біля кнопки ▶):

| Конфігурація | Що робить |
|---|---|
| **Bookforhire (PostgreSQL)** | спершу виконує `docker compose up -d --wait`, потім запускає застосунок на :8080 |
| **All tests** | усі 76 тестів (потрібен запущений Docker Desktop) |
| **docker compose up / down** | підняти / зупинити контейнер `bookforhire-postgres` |

Перевірено 09.12.2026 на Docker Desktop 4.102: міграції 001–006, пошук, автори, **76/76 тестів** зелені.

Контейнер має те саме ім'я, що й у pz -2-3 (`bookforhire-postgres`), тому перед запуском
цього завдання зупиніть контейнер іншого: у його папці `docker compose down`.

Перевірити FTS у БД:
```bash
docker exec -it bookforhire-postgres psql -U bookforhire -d bookforhire \
  -c "SELECT title, search_vector FROM books WHERE id = 21;"
docker exec -it bookforhire-postgres psql -U bookforhire -d bookforhire \
  -c "SELECT title, ts_rank(search_vector, plainto_tsquery('simple','Франко')) AS rank
      FROM books WHERE search_vector @@ plainto_tsquery('simple','Франко') ORDER BY rank DESC;"
```
