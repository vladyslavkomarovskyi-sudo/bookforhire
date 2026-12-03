# Практичне заняття 1.5 — тести та обробка помилок (Bookforhire)

Сутність — **`Book`** (книга): `title`, `author`, `price`, `year`, `genre`, `coverUrl`, `description`.
Проєкт — продовження `pz-1-2` (повний CRUD): додано валідацію вхідних даних, глобальну обробку
помилок у єдиному форматі та три рівні тестів.

Стек: Spring Boot 3.4.13, Java 21, Maven.

## Що зроблено

| Крок завдання | Де в коді |
|---|---|
| 1. Модульний тест сервісу (Mockito) | `src/test/.../service/BookServiceImplTest.java` |
| 2. Інтеграційний тест контролера (`@WebMvcTest` + `MockMvc`) | `src/test/.../web/BookControllerTest.java` |
| 3. Валідація вхідного DTO | `BookRequest` (`@NotBlank`, `@NotNull`, `@Positive`), `@Valid` у `BookController`, залежність `spring-boot-starter-validation` |
| 4. Глобальна обробка помилок | `web/GlobalExceptionHandler.java` (`@RestControllerAdvice`), `web/dto/ErrorResponse.java`; з `BookNotFoundException` прибрано `@ResponseStatus` |
| 5. Тести на помилки | `404` і `400` зі структурованим тілом — у `BookControllerTest` і `BookApiIntegrationTest` |
| Додатково | модульні тести маппера та репозиторію, наскрізний тест `@SpringBootTest` |

### Правила валідації `BookRequest`

| Поле | Правило | Повідомлення |
|---|---|---|
| `title` | `@NotBlank` | назва обов'язкова |
| `author` | `@NotBlank` | автор обов'язковий |
| `price` | `@NotNull`, `@Positive` | ціна обов'язкова / ціна має бути додатною |
| `year` | `@Positive` (необов'язкове) | рік має бути додатним |
| `genre` | `@NotBlank` | жанр обов'язковий |

### Єдиний формат помилки

Усі помилки API повертаються як `ErrorResponse`:

```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Помилка валідації",
  "details": ["price: ціна має бути додатною", "title: назва обов'язкова"]
}
```

| Ситуація | Виняток | Код |
|---|---|---|
| Книгу з таким id не знайдено | `BookNotFoundException` | `404` |
| Тіло не пройшло `@Valid` | `MethodArgumentNotValidException` | `400` + `details` по полях |
| Тіло — не JSON / поле не того типу | `HttpMessageNotReadableException` | `400` |
| id у шляху не число (`/api/books/abc`) | `MethodArgumentTypeMismatchException` | `400` |

## Структура тестів

| Рівень | Клас | Що піднімає | Залежності | Тестів |
|---|---|---|---|---|
| Unit | `BookServiceImplTest` | нічого (`new`) | репозиторій — `mock()`, маппер справжній | 10 |
| Unit | `BookMapperTest` | нічого | немає | 3 |
| Unit | `InMemoryBookRepositoryTest` | нічого | немає | 5 |
| Integration — зріз | `BookControllerTest` | лише веб-шар (`@WebMvcTest`) | сервіс — `@MockBean` | 13 |
| Integration — наскрізний | `BookApiIntegrationTest` | весь застосунок (`@SpringBootTest`) | реальні | 7 |
| Smoke | `BookforhireApplicationTests` | весь застосунок | реальні | 1 |

Наскрізні тести автономні: перед кожним тестом сховище очищається (`repository.deleteAll()`),
і кожен тест сам створює потрібні книги через `POST` — не покладається на сидер чи конкретні id.

## Звіт про покриття

### Покриті сценарії

| Операція | Успіх | `404` (немає книги) | `400` (невалідні дані) |
|---|---|---|---|
| `GET /api/books` | ✅ `200`, перелік карток (зріз + наскрізний) | — | — |
| `GET /api/books?genre=` | ✅ фільтр передається в сервіс; без урахування регістру (сервіс, репозиторій, наскрізний) | — | — |
| `GET /api/books/{id}` | ✅ `200` з деталями | ✅ тіло помилки перевірено | ✅ `/api/books/abc` |
| `POST /api/books` | ✅ `201`, повертається призначений `id` | — | ✅ 4 порушення в `details`; ✅ зламаний JSON; сервіс не викликається |
| `PUT /api/books/{id}` | ✅ `200`, `id` зберігається | ✅ сервіс нічого не зберігає | ✅ сервіс не викликається |
| `DELETE /api/books/{id}` | ✅ `204` без тіла | ✅ тіло помилки перевірено | — |

На рівні сервісу окремо перевірено: `create` зберігає книгу й повертає призначений `id`,
`update` для неіснуючої книги **не** викликає `save`, порожній жанр означає «без фільтра».

### Непокриті сценарії й чому

- **`500 Internal Server Error`** — у застосунку немає джерела непередбачених помилок
  (in-memory сховище не падає), тому окремого обробника й тесту немає. З'явиться разом із базою
  даних (Модуль 2).
- **Паралельний доступ** (кілька запитів одночасно змінюють одну книгу) — сховище побудоване
  на `ConcurrentHashMap` і `AtomicLong`, але багатопотокові тести виходять за межі заняття.
- **Обмеження довжини полів, формат `coverUrl`, верхня межа року** — таких правил у DTO немає,
  отже й тестувати нічого. Можна додати `@Size`, `@Pattern`, `@Max` за потреби.
- **Сидер `BookSeeder`** — не тестується навмисно: тести самодостатні й не залежать від
  стартових даних (наскрізні тести очищають сховище перед кожним тестом).
- **Роздача статики** (`/covers/*.jpg`) — це стандартна поведінка Spring Boot, не наш код.
- **Тест у реальному браузері / UI** — у проєкті немає клієнтської частини.

## Запуск

> ⚠️ Тести Mockito **не працюють під новішими JDK** (напр. 25) — запускайте під **Java 21**.

```bash
./mvnw test                   # Windows: mvnw.cmd test
./mvnw spring-boot:run        # застосунок на http://localhost:8080
```

Якщо типово стоїть інша Java, у PowerShell перед запуском:
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"   # шлях до вашого JDK 21
.\mvnw.cmd test
```

Очікувано: `BUILD SUCCESS`, усі тести зелені.

Приклади HTTP-запитів, включно з помилками `400` і `404`, — у [`requests.md`](./requests.md).
