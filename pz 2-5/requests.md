# Приклади запитів — Bookforhire (заняття 2.5: пагінація, повнотекстовий пошук, фільтр)

Передумови — піднята БД і застосунок (Java 21):
```bash
docker compose up -d
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

Відповіді нижче — для чистої бази (25 стартових книг, 18 авторів). Команди — для **bash**
(Git Bash); варіант для **PowerShell** — у кінці файлу.

---

## 1. Пагінований перелік: ДВІ РІЗНІ СТОРІНКИ

За ціною, при однаковій ціні — за id (стабільний порядок), по 5 книг.

**Сторінка 0:**
```bash
curl "http://localhost:8080/api/books/page?page=0&size=5&sort=price,asc&sort=id,asc"
```
```json
{
  "content": [
    { "id": 19, "title": "Камінний хрест",   "author": "Василь Стефаник",    "price": 110.00, "coverUrl": "/covers/kaminnyi-khrest.jpg" },
    { "id": 9,  "title": "Наталка Полтавка", "author": "Іван Котляревський", "price": 120.00, "coverUrl": "/covers/natalka-poltavka.jpg" },
    { "id": 17, "title": "Я (Романтика)",    "author": "Микола Хвильовий",   "price": 130.00, "coverUrl": "/covers/ya-romantyka.jpg" },
    { "id": 22, "title": "Украдене щастя",   "author": "Іван Франко",        "price": 130.00, "coverUrl": "/covers/ukradene-shchastia.jpg" },
    { "id": 16, "title": "Мина Мазайло",     "author": "Микола Куліш",       "price": 140.00, "coverUrl": "/covers/myna-mazailo.jpg" }
  ],
  "page": 0, "size": 5, "totalElements": 25, "totalPages": 5
}
```

**Сторінка 1:**
```bash
curl "http://localhost:8080/api/books/page?page=1&size=5&sort=price,asc&sort=id,asc"
```
```json
{
  "content": [
    { "id": 4,  "title": "Intermezzo",           "author": "Михайло Коцюбинський", "price": 150.00, "...": "..." },
    { "id": 21, "title": "Мойсей",               "author": "Іван Франко",          "price": 150.00, "...": "..." },
    { "id": 3,  "title": "Лісова пісня",         "author": "Леся Українка",        "price": 160.00, "...": "..." },
    { "id": 18, "title": "Зачарована Десна",     "author": "Олександр Довженко",   "price": 170.00, "...": "..." },
    { "id": 2,  "title": "Тіні забутих предків", "author": "Михайло Коцюбинський", "price": 180.00, "...": "..." }
  ],
  "page": 1, "size": 5, "totalElements": 25, "totalPages": 5
}
```

Інше сортування:
```bash
curl "http://localhost:8080/api/books/page?size=3&sort=price,desc"     # 290, 280, 270
curl "http://localhost:8080/api/books/page?size=3&sort=year,desc"      # 2010, 1979, 1968
curl "http://localhost:8080/api/books/page?size=5&sort=author.name"    # за іменем автора (поле зв'язку)
curl -i "http://localhost:8080/api/books/page?sort=nonexistent"        # → 400
```

---

## 2. Повнотекстовий пошук

**За одним словом** (назва, автор або опис):
```bash
curl -G "http://localhost:8080/api/books/search" --data-urlencode "q=Франко"
```
```json
[
  { "id": 5,  "title": "Захар Беркут",      "author": "Іван Франко", "price": 200.00, "...": "..." },
  { "id": 20, "title": "Перехресні стежки", "author": "Іван Франко", "price": 230.00, "...": "..." },
  { "id": 21, "title": "Мойсей",            "author": "Іван Франко", "price": 150.00, "...": "..." },
  { "id": 22, "title": "Украдене щастя",    "author": "Іван Франко", "price": 130.00, "...": "..." }
]
```

**Кілька слів звужують результат** (слова з'єднуються через «І»):
```bash
curl -G "http://localhost:8080/api/books/search" --data-urlencode "q=Іван"
# → 9 книг: Іван Франко, Іван Багряний, Іван Котляревський, Іван Нечуй-Левицький

curl -G "http://localhost:8080/api/books/search" --data-urlencode "q=Іван Франко"
# → 4 книги — лише Франко

curl -G "http://localhost:8080/api/books/search" --data-urlencode "q=історичний роман"
# → «Маруся Чурай» (Історичний роман у віршах) і «Чорна рада» (Перший український історичний роман)
```

**Шукає за словом, а не підрядком:**
```bash
curl -G "http://localhost:8080/api/books/search" --data-urlencode "q=Кобзар"   # → «Кобзар»
curl -G "http://localhost:8080/api/books/search" --data-urlencode "q=Кобз"     # → []  (LIKE знайшов би)
```

**Ранжування за релевантністю** (`ts_rank`; назва важить більше за опис). Додамо книгу, у якої
слово «Кобзар» лише в описі:
```bash
curl -i -X POST http://localhost:8080/api/books \
  -H "Content-Type: application/json" \
  -d '{ "title": "Шевченкіана", "author": "Укладач", "price": 199.00, "year": 2014,
        "genre": "Публіцистика", "description": "Нариси про історію видань Кобзар." }'

curl -G "http://localhost:8080/api/books/search" --data-urlencode "q=Кобзар"
# → [ «Кобзар» (слово в назві, вага A), «Шевченкіана» (слово в описі, вага C) ]
```

**Пошук бачить нові й змінені книги** (вектор оновлює тригер):
```bash
curl -G "http://localhost:8080/api/books/search" --data-urlencode "q=Шевченкіана"   # одразу після POST
```

---

## 3. Фільтр за полем (+ пагінація)

**За жанром:**
```bash
curl -G "http://localhost:8080/api/books/page" --data-urlencode "genre=Драма" -d sort=price,asc
# → Наталка Полтавка (120), Украдене щастя (130), Мина Мазайло (140), Лісова пісня (160); totalElements = 4
```

**За частиною імені автора:**
```bash
curl -G "http://localhost:8080/api/books/page" --data-urlencode "author=Франко" -d size=2 -d sort=price,asc
```
```json
{
  "content": [
    { "id": 22, "title": "Украдене щастя", "author": "Іван Франко", "price": 130.00, "...": "..." },
    { "id": 21, "title": "Мойсей",         "author": "Іван Франко", "price": 150.00, "...": "..." }
  ],
  "page": 0, "size": 2, "totalElements": 4, "totalPages": 2
}
```

**Обидва фільтри разом:**
```bash
curl -G "http://localhost:8080/api/books/page" --data-urlencode "genre=Поезія" --data-urlencode "author=Костенко"
# → «Маруся Чурай»
```

---

## 4. CRUD, VIEW і функція (як на 2.3 — тепер з окремими авторами)

```bash
curl http://localhost:8080/api/books/1                               # автор у JSON — рядок, як і раніше
curl http://localhost:8080/api/books/discounted                      # VIEW books_discounted (ціна < 200)
curl -G http://localhost:8080/api/books/count --data-urlencode "author=Іван Франко"   # → 4

# новий автор створюється сам; наявний — перевикористовується (без дублікатів)
curl -i -X POST http://localhost:8080/api/books \
  -H "Content-Type: application/json" \
  -d '{ "title": "Гуси-лебеді летять", "author": "Михайло Стельмах", "price": 175.00, "year": 1964, "genre": "Проза" }'
```

Перевірка в БД:
```bash
docker exec -it bookforhire-postgres psql -U bookforhire -d bookforhire \
  -c "SELECT a.name, count(*) FROM books b JOIN authors a ON a.id = b.author_id GROUP BY a.name ORDER BY 2 DESC;"
```

---

## 5. N+1 у логах SQL

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=sqllog
curl "http://localhost:8080/api/books/page?size=5"
```
У лозі — **один** `select ... from books b1_0 left join authors a1_0 on a1_0.id=b1_0.author_id ...`
(автори разом із книгами, `@EntityGraph`). Порівняння «1 + N» проти «1» з підрахунком запитів —
тести `BookRepositoryDataJpaTest` (див. README).

---

## Варіант для Windows PowerShell

```powershell
$api = "http://localhost:8080/api/books"
function enc($s) { [uri]::EscapeDataString($s) }

# дві сторінки
Invoke-RestMethod "$api/page?page=0&size=5&sort=price,asc&sort=id,asc" | ConvertTo-Json -Depth 4
Invoke-RestMethod "$api/page?page=1&size=5&sort=price,asc&sort=id,asc" | ConvertTo-Json -Depth 4

# пошук
Invoke-RestMethod "$api/search?q=$(enc 'Франко')"
Invoke-RestMethod "$api/search?q=$(enc 'Іван Франко')"

# фільтр
Invoke-RestMethod "$api/page?author=$(enc 'Франко')&size=2&sort=price,asc" | ConvertTo-Json -Depth 4
Invoke-RestMethod "$api/page?genre=$(enc 'Поезія')&author=$(enc 'Костенко')" | ConvertTo-Json -Depth 4
```
