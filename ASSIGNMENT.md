# Практичне заняття 2.6 — MongoDB на практиці: документна колекція у власному проєкті

**Дисципліна:** Розробка застосунків на Spring Boot
**Модуль 2:** Робота з базами даних
**Тип заняття:** практичне (2 год)

## Мета

Додати у **власний проєкт** документну базу даних **MongoDB** для сутності, якій пасує гнучка
структура (наприклад, коментарі/відгуки/логи до вашої моделі), за патерном, показаним на занятті
2.4. Реалізувати повний CRUD документної колекції через Spring Data MongoDB (`@Document`,
`MongoRepository`), запити за полями документа (похідні методи) і застосувати **polyglot
persistence**: основні дані лишаються в PostgreSQL, документи — у MongoDB. Покрити Mongo-шар
інтеграційним тестом через Testcontainers. Лише backend, у **власному репозиторії**.

## Бали

Заняття **2/6 (ПЗ)** — максимум **7 балів**.

Бали виставляються за результатами **усного опитування викладача** — **7 питань по 1 балу**
за кожне. Питання стосуються **пройденого на занятті матеріалу та виконаної практичної роботи**,
наприклад: що таке документна база даних і коли вона доречна, а коли — реляційна; що робить
анотація `@Document` і поле `@Id`; що дає `MongoRepository` і як працюють похідні методи
(derived queries); що таке polyglot persistence; чому між Postgres і Mongo немає зовнішнього
ключа і як забезпечується узгодженість двох сховищ; як підняти MongoDB у Docker і підключити
`spring-boot-starter-data-mongodb`; як перевірити Mongo-шар інтеграційним тестом через Testcontainers.

## Передумови

- Переглянуто заняття 2.4 («MongoDB — коли і як»: `@Document`, `MongoRepository`, похідні методи,
  polyglot persistence) — цей практикум застосовує той самий підхід до **вашої** предметної області.
- Ваш основний каталог уже працює на **PostgreSQL** (практичні 2.3/2.5).
- Маєте запущений **Docker** (для MongoDB і для Testcontainers) і JDK 21.

## Що здати

1. У **вашому** проєкті піднято **MongoDB у Docker**, підключено `spring-boot-starter-data-mongodb`.
2. Документ (`@Document`) для доречної сутності (коментар/відгук/лог до вашої моделі) з полем
   `@Id` і полем-зв'язком на основну сутність (напр. `bookId` — **не** зовнішній ключ БД).
3. `MongoRepository` з **повним CRUD** і хоча б одним **похідним методом** (запит за полем документа).
4. Ендпоінти під-ресурсу (`/api/<основна>/{id}/<документи>`): створити, прочитати перелік, видалити.
5. Перевірка **узгодженості сховищ у коді**: перед додаванням документа переконатися, що основна
   сутність існує в PostgreSQL (інакше `404`).
6. **Інтеграційний тест** Mongo-шару через **Testcontainers** (контейнер Mongo) — зелений, автономний.
7. У `README` вашого проєкту — обґрунтування, **ЧОМУ саме ця сутність у Mongo, а не в Postgres**.

## Критерії

- CRUD документної колекції працює; похідний метод повертає документи за полем.
- Основні дані лишаються в Postgres, документи — у Mongo (polyglot persistence); зв'язок між
  ними — звичайне поле, узгодженість забезпечує застосунок.
- Тест Mongo-шару йде проти реального Mongo (Testcontainers), автономний (чистить стан, кожен
  тест готує свої дані) і зелений.
- Предметна область **власна** (поля документа відрізняються від еталона).

## Цільовий результат

![Цільова структура (книгарня + коментарі в Mongo)](./media/target-structure.svg)

---

## Покрокові завдання

> Наскрізний приклад тут — **книгарня**: основна сутність `Book` у PostgreSQL, а **коментарі**
> до книги (`Comment`) — у MongoDB. Ви робите те саме для **своєї** сутності й свого доречного
> документа. Код рішення не наводиться — лише орієнтири, анотації та скелети сигнатур.

### Крок 1. Підняти MongoDB і підключити залежність

ПІДКАЗКА: у ваш `docker-compose.yml` додайте сервіс Mongo (образ `mongo:7`), прокиньте порт
`27017`. У `pom.xml` додайте стартер `org.springframework.boot:spring-boot-starter-data-mongodb`.
У `application.yaml` вкажіть підключення, напр.:
```yaml
spring:
  data:
    mongodb:
      uri: mongodb://localhost:27017/<ваша-база>
```

### Крок 2. Обрати ДОРЕЧНУ сутність для документа

Оберіть дані, яким пасує **гнучка структура без наперед-оголошеної схеми** (коментарі, відгуки,
логи подій, нотатки). У `README` вашого проєкту коротко обґрунтуйте вибір: чому ця сутність у
Mongo, а основний каталог — у Postgres.

![Polyglot persistence: кожні дані — у придатному сховищі](./media/polyglot-persistence.svg)

### Крок 3. Створити клас-документ (`@Document`)

Факти (звірено з документацією Spring Data MongoDB [1]):
- **`@Document`** застосовується на рівні класу, щоб позначити його кандидатом на відображення
  в базу; можна вказати назву колекції, де зберігатимуться дані;
- **`@Id`** — на рівні поля, позначає поле ідентифікації; воно мапиться на поле `_id` документа.

Скелет (БЕЗ тіла — реалізуєте самі; поля — **свої**):
```java
@Document("comments")           // назва вашої колекції
public class Comment {
    @Id private String id;      // _id документа (рядок)
    private Long bookId;        // зв'язок з основною сутністю (НЕ зовнішній ключ БД)
    private String author;
    private String text;
    private Instant createdAt;  // для сортування «найновіші спершу»
    // конструктори, гетери/сетери
}
```

### Крок 4. Репозиторій на `MongoRepository` + похідний метод

`MongoRepository<T, ID>` дає готові CRUD-методи (реалізацію генерує Spring Data MongoDB) [2]. Тип
ключа — `String` (бо `_id` — рядок). Додайте **похідний метод** (derived query) — Spring Data
будує запит за іменем методу [2]:
```java
public interface CommentRepository extends MongoRepository<Comment, String> {
    List<Comment> findByBookIdOrderByCreatedAtDesc(Long bookId);   // документи однієї книги
}
```

### Крок 5. Сервіс + узгодженість сховищ у коді

![Додавання коментаря: шлях крізь шари + перевірка існування](./media/crud-flow.svg)

У сервісі перед збереженням документа перевіряйте, що основна сутність існує в PostgreSQL —
інакше `404`. Між сховищами **немає зовнішнього ключа**, тож цю узгодженість гарантує застосунок:
```java
public CommentDto add(Long bookId, CommentRequest req) {
    if (!bookRepository.existsById(bookId)) {
        throw new BookNotFoundException(bookId);   // → 404
    }
    // зібрати Comment (createdAt = Instant.now()), зберегти в Mongo, повернути DTO
}
```
Назовні віддавайте **DTO**, а не доменний документ (той самий принцип, що й з реляційними DTO).

### Крок 6. Ендпоінти під-ресурсу

Документи — під-ресурс основної сутності. Типовий набір:

| Метод | Шлях | Призначення |
|---|---|---|
| `GET` | `/api/books/{id}/comments` | перелік документів (найновіші спершу) |
| `POST` | `/api/books/{id}/comments` | додати (`201 Created`; `404`, якщо книги немає) |
| `DELETE` | `/api/comments/{commentId}` | видалити документ |

Вхідний DTO позначте `@Valid` (напр. `@NotBlank` на тексті) — некоректні дані дадуть `400` через
глобальний обробник помилок із заняття 1.4.

### Крок 7. Інтеграційний тест Mongo-шару (Testcontainers)

Перевірте роботу з **реальним** Mongo у контейнері. ПІДКАЗКА: піднімайте контейнер Mongo через
Testcontainers (`MongoDBContainer`), а адресу підставляйте в контекст через `@ServiceConnection` [3]:
```java
@SpringBootTest
@Testcontainers
class CommentApiIntegrationTest {

    @Container @ServiceConnection
    static MongoDBContainer mongo = new MongoDBContainer("mongo:7");

    // кожен тест САМ готує свої дані; перевіряє лише те, що створив
    @Test void addAndList_roundTrip() { /* додати 2 коментарі → GET повертає 2, найновіший перший */ }
    @Test void add_toMissingBook_returns404() { /* книги немає → коментар не зберігається */ }
}
```
Тести **автономні**: `@BeforeEach` чистить колекцію (`commentRepository.deleteAll()`), кожен тест
створює свої документи й перевіряє **лише їх**. Перевірте автономію прогоном із випадковим
порядком методів (`MethodOrderer$Random`).

> Для роботи з двома сховищами в тесті підніміть обидва контейнери (Postgres + Mongo) — за
> зразком спільного базового класу з попередніх занять (singleton-контейнери + підстановка
> властивостей). Образ Postgres — `postgres:16-alpine` (Debian-образ відхиляє стару назву поясу
> `Europe/Kiev`). Ryuk на Rancher вимикайте на рівні проєкту (`TESTCONTAINERS_RYUK_DISABLED=true`).

---

## 🏠 Самостійна робота

- Якщо не встигли на парі — завершити CRUD документної колекції (усі ендпоінти + тест).
- Додати **вкладені документи** (напр. відповіді на коментар: масив `replies` усередині `Comment`)
  — це і є перевага документної моделі: вкладена структура зберігається в одному документі без
  окремої таблиці й `JOIN`.
- Додати запит **за вкладеним полем** (напр. знайти коментарі, де є відповідь певного автора) —
  похідним методом або через `@Query` MongoDB.
- У `requests.md` показати: додавання коментаря, перелік (найновіші спершу), `404` на коментар
  до неіснуючої книги, `400` на порожній текст.

---

## Запуск і перевірка

### Вимоги до середовища

**Spring Boot 3.4.x**, **Java 21**, запущений **Docker** (MongoDB + Testcontainers). Тести
запускайте **під JDK 21** — під новішою JDK Mockito падає:
```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)    # macOS
cd <ваш-проєкт> && ./mvnw test
```

### Підняти бази й застосунок

```bash
docker compose up -d          # PostgreSQL + MongoDB у Docker
./mvnw spring-boot:run
```
Перевірка: `curl http://localhost:8080/api/books/1/comments`.

### Нотатка про Testcontainers на Rancher Desktop

Ryuk (прибиральник контейнерів) не монтує docker-сокет Rancher. Вимкніть його на рівні проєкту
(surefire-плагін у `pom.xml`):
```xml
<environmentVariables>
  <TESTCONTAINERS_RYUK_DISABLED>true</TESTCONTAINERS_RYUK_DISABLED>
</environmentVariables>
```
Мінус: без Ryuk контейнери прибираються лише при нормальному завершенні JVM; при `kill -9`
лишаться висіти — чистити вручну (`docker ps` → `docker rm -f`).

### Порт 8080 уже зайнято

macOS/Linux: `lsof -i :8080` і `kill $(lsof -t -i :8080)`.
Windows: `netstat -ano | findstr :8080` → `taskkill /PID <PID> /F`.
Або інший порт: `./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8081`.

---

## Джерела

1. Spring Data MongoDB Documentation. *Mapping — @Document and @Id.* https://docs.spring.io/spring-data/mongodb/reference/mongodb/mapping/mapping.html
2. Spring Data MongoDB Documentation. *Repositories — MongoRepository and derived query methods.* https://docs.spring.io/spring-data/mongodb/reference/mongodb/repositories/repositories.html
3. Spring Boot Documentation. *Testcontainers — @ServiceConnection, MongoDBContainer.* https://docs.spring.io/spring-boot/reference/testing/testcontainers.html
