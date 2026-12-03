# Приклади запитів — Bookforhire (заняття 2.3: PostgreSQL, Liquibase, пагінація, VIEW/функція)

Передумови — піднята БД і застосунок (Java 21):
```bash
docker compose up -d
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

Відповіді нижче — для чистої бази (25 стартових книг із міграцій `002` і `003`).
Команди написані для **bash** (Git Bash). Для **PowerShell** — у кінці файлу.

---

## 1. Пагінований перелік: ДВІ РІЗНІ СТОРІНКИ

Сортування за ціною (а при однаковій ціні — за id, щоб порядок був стабільним), по 5 книг.

**Сторінка 0:**
```bash
curl "http://localhost:8080/api/books/page?page=0&size=5&sort=price,asc&sort=id,asc"
```
```json
{
  "content": [
    { "id": 19, "title": "Камінний хрест",   "author": "Василь Стефаник",   "price": 110.00, "coverUrl": "/covers/kaminnyi-khrest.jpg" },
    { "id": 9,  "title": "Наталка Полтавка", "author": "Іван Котляревський", "price": 120.00, "coverUrl": "/covers/natalka-poltavka.jpg" },
    { "id": 17, "title": "Я (Романтика)",    "author": "Микола Хвильовий",  "price": 130.00, "coverUrl": "/covers/ya-romantyka.jpg" },
    { "id": 22, "title": "Украдене щастя",   "author": "Іван Франко",       "price": 130.00, "coverUrl": "/covers/ukradene-shchastia.jpg" },
    { "id": 16, "title": "Мина Мазайло",     "author": "Микола Куліш",      "price": 140.00, "coverUrl": "/covers/myna-mazailo.jpg" }
  ],
  "page": 0, "size": 5, "totalElements": 25, "totalPages": 5
}
```

**Сторінка 1** (наступні 5 книг):
```bash
curl "http://localhost:8080/api/books/page?page=1&size=5&sort=price,asc&sort=id,asc"
```
```json
{
  "content": [
    { "id": 4,  "title": "Intermezzo",           "price": 150.00, "...": "..." },
    { "id": 21, "title": "Мойсей",               "price": 150.00, "...": "..." },
    { "id": 3,  "title": "Лісова пісня",         "price": 160.00, "...": "..." },
    { "id": 18, "title": "Зачарована Десна",     "price": 170.00, "...": "..." },
    { "id": 2,  "title": "Тіні забутих предків", "price": 180.00, "...": "..." }
  ],
  "page": 1, "size": 5, "totalElements": 25, "totalPages": 5
}
```

## 2. Інші варіанти пагінації та сортування

```bash
# без параметрів: сторінка 0, розмір 20 → 20 книг, totalPages = 2
curl "http://localhost:8080/api/books/page"

# остання сторінка при size=10 → 5 книг (25 = 10 + 10 + 5)
curl "http://localhost:8080/api/books/page?page=2&size=10"

# найдорожчі спочатку
curl "http://localhost:8080/api/books/page?size=3&sort=price,desc"
# → Записки українського самашедшого (290), Сад Гетсиманський (280), Жовтий князь (270)

# найновіші спочатку (поле year → колонка publish_year)
curl "http://localhost:8080/api/books/page?size=3&sort=year,desc"
# → Записки українського самашедшого (2010), Маруся Чурай (1979), Собор (1968)

# за назвою А→Я
curl "http://localhost:8080/api/books/page?size=5&sort=title,asc"
```

## 3. Фільтр за жанром разом із пагінацією

```bash
curl -G "http://localhost:8080/api/books/page" \
  --data-urlencode "genre=Поезія" -d size=2 -d sort=price,desc
```
```json
{
  "content": [
    { "id": 1,  "title": "Кобзар",       "price": 250.00, "...": "..." },
    { "id": 10, "title": "Маруся Чурай", "price": 230.00, "...": "..." }
  ],
  "page": 0, "size": 2, "totalElements": 4, "totalPages": 2
}
```
Друга сторінка цього ж фільтра (`page=1`) — «Енеїда» (210) і «Мойсей» (150).

## 4. Помилки пагінації

```bash
# сортування за неіснуючим полем → 400 (а не 500)
curl -i "http://localhost:8080/api/books/page?sort=nonexistent,asc"
```
```json
{ "status": 400, "error": "Bad Request", "message": "Некоректний параметр сортування або пагінації", "details": ["..."] }
```

---

## 5. VIEW і збережена функція (оглядово)

```bash
# книги зі знижкою — читання SQL-view books_discounted (ціна < 200), від найдешевшої
curl http://localhost:8080/api/books/discounted
# → 11 книг: Камінний хрест (110), Наталка Полтавка (120), ..., Кайдашева сім'я (190)

# кількість книг автора — рахує збережена функція count_books_by_author у самій БД
curl -G http://localhost:8080/api/books/count --data-urlencode "author=Іван Франко"
# → 4   (Захар Беркут, Перехресні стежки, Мойсей, Украдене щастя)

# без параметра author → 400
curl -i http://localhost:8080/api/books/count
```

Те саме напряму в БД:
```bash
docker exec -it bookforhire-postgres psql -U bookforhire -d bookforhire \
  -c "SELECT title, price FROM books_discounted ORDER BY price;"
docker exec -it bookforhire-postgres psql -U bookforhire -d bookforhire \
  -c "SELECT count_books_by_author('Іван Франко');"
```

---

## 6. CRUD (як у Модулі 1 — тепер дані в PostgreSQL)

```bash
# весь перелік без пагінації (лишився для сумісності) і фільтр
curl http://localhost:8080/api/books
curl -G http://localhost:8080/api/books --data-urlencode "genre=Драма"

# одна книга
curl http://localhost:8080/api/books/1

# створити → 201; id = 26, бо міграція 003 зсунула лічильник (RESTART WITH 26)
curl -i -X POST http://localhost:8080/api/books \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Гуси-лебеді летять",
    "author": "Михайло Стельмах",
    "price": 175.00,
    "year": 1964,
    "genre": "Проза",
    "coverUrl": "/covers/zemlia.jpg",
    "description": "Автобіографічна повість про дитинство."
  }'

# оновити → 200
curl -i -X PUT http://localhost:8080/api/books/26 \
  -H "Content-Type: application/json" \
  -d '{ "title": "Гуси-лебеді летять", "author": "Михайло Стельмах", "price": 185.00, "year": 1964, "genre": "Проза" }'

# видалити → 204
curl -i -X DELETE http://localhost:8080/api/books/26

# неіснуюча книга → 404
curl -i http://localhost:8080/api/books/999

# невалідне тіло → 400 з переліком проблем
curl -i -X POST http://localhost:8080/api/books \
  -H "Content-Type: application/json" \
  -d '{ "title": "", "author": "", "price": -5, "genre": "" }'
```

**Персистентність:** створіть книгу, перезапустіть застосунок — вона лишиться (на відміну від
in-memory). Перевірка в БД:
```bash
docker exec -it bookforhire-postgres psql -U bookforhire -d bookforhire \
  -c "SELECT id, title, author, price FROM books ORDER BY id DESC LIMIT 5;"
```

---

## 7. Liquibase: перевірити міграції

```bash
# журнал застосованих змін
docker exec -it bookforhire-postgres psql -U bookforhire -d bookforhire \
  -c "SELECT id, author, filename, orderexecuted FROM databasechangelog ORDER BY orderexecuted;"
# → 001-create-books, 002-seed-books, 003-seed-more-books,
#   004-create-discounted-view, 004-create-count-function

# таблиці
docker exec -it bookforhire-postgres psql -U bookforhire -d bookforhire -c "\dt"
# → books, databasechangelog, databasechangeloglock
```

- **Повторний старт** — у логах: `Database is up to date, no changesets to execute`.
- **Чиста база:** `docker compose down -v && docker compose up -d`, запустити застосунок —
  Liquibase знову створить таблицю, view, функцію й 25 книг.

---

## Варіант для Windows PowerShell

```powershell
$api = "http://localhost:8080/api/books"

# дві сторінки
Invoke-RestMethod "$api/page?page=0&size=5&sort=price,asc&sort=id,asc" | ConvertTo-Json -Depth 4
Invoke-RestMethod "$api/page?page=1&size=5&sort=price,asc&sort=id,asc" | ConvertTo-Json -Depth 4

# фільтр + пагінація
Invoke-RestMethod "$api/page?genre=$([uri]::EscapeDataString('Поезія'))&size=2&sort=price,desc" | ConvertTo-Json -Depth 4

# view і функція
Invoke-RestMethod "$api/discounted"
Invoke-RestMethod "$api/count?author=$([uri]::EscapeDataString('Іван Франко'))"

# створити
$json = '{"title":"Гуси-лебеді летять","author":"Михайло Стельмах","price":175.00,"year":1964,"genre":"Проза"}'
Invoke-WebRequest $api -Method Post -ContentType "application/json; charset=utf-8" `
  -Body ([Text.Encoding]::UTF8.GetBytes($json)) | Select-Object StatusCode, Content
```
