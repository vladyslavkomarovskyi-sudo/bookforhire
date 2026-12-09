# Приклади запитів — Bookforhire (практичне 1.3: CRUD власної сутності)

Бекенд має бути запущений (порт 8080, JDK 21):

```bash
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

або запустіть `BookforhireApplication` з IntelliJ IDEA.

Усі шість операцій: перелік, фільтр за жанром, одна книга, створення, оновлення, видалення.
Під час кожного запуску `BookSeeder` додає 5 стартових книг (id 1–5). Дані зберігаються
в пам'яті, тому після перезапуску все повертається до початкового стану.

Команди нижче написані для **bash** (Git Bash, macOS, Linux). Варіант для **PowerShell** — в кінці файлу.

---

## 1. Перелік книг

```bash
curl http://localhost:8080/api/books
```

## 2. Перелік із фільтром за жанром

```bash
curl -G http://localhost:8080/api/books --data-urlencode "genre=Проза"
```

Поверне лише книги жанру «Проза» (id 2 і 4). Порівняння без урахування регістру.
`--data-urlencode` потрібен, щоб кирилиця коректно потрапила в URL
(це те саме, що `http://localhost:8080/api/books?genre=%D0%9F%D1%80%D0%BE%D0%B7%D0%B0`).

## 3. Одна книга з деталями

```bash
curl http://localhost:8080/api/books/1
```

## 4. Створити книгу (POST → 201 Created)

```bash
curl -i -X POST http://localhost:8080/api/books \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Маруся Чурай",
    "author": "Ліна Костенко",
    "price": 230.00,
    "year": 1979,
    "genre": "Поезія",
    "coverUrl": "/covers/kobzar.jpg",
    "description": "Історичний роман у віршах."
  }'
```

Очікувано: `HTTP/1.1 201` і JSON створеної книги з призначеним `id` (6 після запуску).

## 5. Оновити книгу (PUT → 200 OK)

```bash
curl -i -X PUT http://localhost:8080/api/books/1 \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Кобзар (повне видання)",
    "author": "Тарас Шевченко",
    "price": 320.00,
    "year": 1860,
    "genre": "Поезія",
    "coverUrl": "/covers/kobzar.jpg",
    "description": "Повне видання з коментарями."
  }'
```

Очікувано: `HTTP/1.1 200` і JSON оновленої книги. `PUT` замінює книгу повністю,
тому передавайте всі поля.

## 6. Оновити неіснуючу книгу → 404

```bash
curl -i -X PUT http://localhost:8080/api/books/999 \
  -H "Content-Type: application/json" \
  -d '{ "title": "X", "author": "Y", "price": 1, "genre": "Проза" }'
```

Очікувано: `HTTP/1.1 404`.

## 7. Видалити книгу (DELETE → 204 No Content)

```bash
curl -i -X DELETE http://localhost:8080/api/books/2
```

Очікувано: `HTTP/1.1 204` (без тіла).

## 8. Видалити неіснуючу книгу → 404

```bash
curl -i -X DELETE http://localhost:8080/api/books/999
```

Очікувано: `HTTP/1.1 404`.

## 9. Запит, що порушує валідацію → 400

Порожня назва й від'ємна ціна (правила `@NotBlank` / `@Positive` у `BookRequest`):

```bash
curl -i -X POST http://localhost:8080/api/books \
  -H "Content-Type: application/json" \
  -d '{ "title": "", "author": "Автор", "price": -5, "genre": "Проза" }'
```

Очікувано: `HTTP/1.1 400`. На цьому занятті тіло помилки — стандартне від Spring Boot
(`timestamp`, `status`, `error`, `path`), книга **не** створюється. Єдиний формат помилок
із переліком порушень з'являється на занятті 1.5.

---

## Варіант для Windows PowerShell

У PowerShell `curl` — це псевдонім `Invoke-WebRequest`, а лапки в JSON ламаються.
Зручніше користуватися `Invoke-RestMethod`:

```powershell
$api = "http://localhost:8080/api/books"

# 1. перелік
Invoke-RestMethod $api

# 2. фільтр за жанром
Invoke-RestMethod "$api`?genre=$([uri]::EscapeDataString('Проза'))"

# 3. одна книга
Invoke-RestMethod "$api/1"

# 4. створити (201)
$json = '{"title":"Маруся Чурай","author":"Ліна Костенко","price":230.00,"year":1979,"genre":"Поезія","coverUrl":"/covers/kobzar.jpg","description":"Історичний роман у віршах."}'
Invoke-WebRequest $api -Method Post -ContentType "application/json; charset=utf-8" `
  -Body ([Text.Encoding]::UTF8.GetBytes($json)) | Select-Object StatusCode, Content

# 5. оновити (200)
Invoke-WebRequest "$api/1" -Method Put -ContentType "application/json; charset=utf-8" `
  -Body ([Text.Encoding]::UTF8.GetBytes($json)) | Select-Object StatusCode, Content

# 7. видалити (204)
Invoke-WebRequest "$api/2" -Method Delete | Select-Object StatusCode

# 6 / 8. неіснуючий id → PowerShell покаже помилку з кодом 404
Invoke-WebRequest "$api/999" -Method Delete
```

---

## Автоматична перевірка

Усі сценарії вище (включно з кодами 201 / 204 / 404 / 400) перевіряє тест
`src/test/java/com/ua/bookforhire/web/BookControllerTest.java`:

```bash
./mvnw test                   # Windows: mvnw.cmd test
```
