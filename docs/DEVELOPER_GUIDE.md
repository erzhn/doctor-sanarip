# Руководство программиста

## Содержание

1. [Общие сведения](#1-общие-сведения)
2. [Репозиторий проекта](#2-репозиторий-проекта)
3. [Технологии и инструменты](#3-технологии-и-инструменты)
4. [Требования к программному обеспечению](#4-требования-к-программному-обеспечению)
5. [Архитектура приложения](#5-архитектура-приложения)
6. [Структура проекта](#6-структура-проекта)
7. [Работа с базой данных](#7-работа-с-базой-данных)
8. [Безопасность](#8-безопасность)
9. [Сборка и запуск](#9-сборка-и-запуск)
10. [REST API](#10-rest-api)
11. [Тесты](#11-тесты)
12. [Как добавить новую функцию](#12-как-добавить-новую-функцию)
13. [Известные ограничения](#13-известные-ограничения)

## 1. Общие сведения

Doctor Sanarip: веб-приложение на Spring Boot, построенное по шаблону MVC. Страницы формируются на сервере, для внешних программ есть REST API.

Руководство предназначено для тех, кто сопровождает и развивает проект. Работа с сайтом описана в [руководстве пользователя](USER_GUIDE.md).

## 2. Репозиторий проекта

Адрес: <https://github.com/erzhn/doctor-sanarip>

```powershell
git clone https://github.com/erzhn/doctor-sanarip
```

| Путь | Что внутри |
|---|---|
| `telemedicine-system/` | исходный код, настройки, тесты, Maven Wrapper |
| `docs/` | руководства и снимки экранов |
| `.github/workflows/ci.yml` | автоматическая сборка и тесты на GitHub |
| `README.md` | краткое описание и запуск |

## 3. Технологии и инструменты

| Технология | Для чего |
|---|---|
| Java 17 | язык |
| Spring Boot 3.5 | основа приложения, встроенный сервер |
| Spring Security | вход, роли, CSRF, проверка JWT |
| Spring Data JPA, Hibernate | работа с базой данных |
| PostgreSQL | хранение данных |
| Flyway | создание и изменение таблиц |
| Thymeleaf | HTML-страницы |
| springdoc-openapi | Swagger UI |
| Lombok | сокращение однотипного кода |
| JUnit 5, MockMvc, embedded-postgres | тесты |
| Maven | сборка |

## 4. Требования к программному обеспечению

- Windows, Linux или macOS
- JDK 17 или новее
- PostgreSQL 15 или новее
- браузер
- интернет при первой сборке

Maven ставить не нужно: `mvnw` скачает его сам. Для разработки удобна IntelliJ IDEA.

## 5. Архитектура приложения

```mermaid
flowchart LR
    B[Браузер] --> C[controller]
    P[Внешняя программа] --> A[controller.api]
    C --> S[service]
    A --> S
    S --> R[repository]
    R --> D[(PostgreSQL)]
    C --> T[Шаблоны Thymeleaf]
```

| Часть MVC | Где находится |
|---|---|
| Model | пакеты `model`, `repository`, `service` |
| View | шаблоны в `resources/templates` |
| Controller | пакеты `controller` и `controller.api` |

Правила, которых придерживается код:

- Контроллер принимает форму, вызывает сервис и выбирает страницу. Бизнес-правил в нём нет.
- Сервис проверяет правила и права, управляет транзакцией. Сайт и API вызывают одни и те же сервисы, поэтому правила у них общие.
- Если правило нарушено, сервис бросает `BusinessException`. Сайт показывает её текст на той же странице, API отвечает кодом 409.
- Если записи нет или она чужая, сервис бросает `NotFoundException`, ответ будет 404.

## 6. Структура проекта

Код лежит в `telemedicine-system/src/main/java/com/telemedicine/system`. Приложение запускает класс `TelemedicineSystemApplication`.

| Пакет | Назначение |
|---|---|
| `controller` | страницы сайта |
| `controller.api` | REST API |
| `service` | бизнес-правила, транзакции, проверка доступа к данным |
| `repository` | запросы к базе |
| `model` | сущности и перечисления |
| `dto` | формы с проверкой полей, ответы API |
| `security` | вход, токены, шифрование |
| `config` | настройки безопасности и Swagger, начальные данные |
| `exception` | `BusinessException`, `NotFoundException` |

Ресурсы лежат в `telemedicine-system/src/main/resources`:

| Путь | Назначение |
|---|---|
| `templates/` | страницы по ролям: `patient`, `doctor`, `admin` |
| `templates/fragments/layout.html` | общий каркас: меню, сообщения, подвал |
| `static/` | стили, скрипты и значок, без внешних библиотек |
| `db/migration/` | скрипты Flyway |
| `application.properties` | общие настройки |
| `application-demo.properties` | настройки профиля с примерами данных |

## 7. Работа с базой данных

Таблицы создаёт Flyway при запуске. Hibernate только сверяет с ними сущности (`ddl-auto=validate`).

- `V1__init.sql` создаёт таблицы.
- `V2__reference_data.sql` добавляет специальности и лекарства.
- `V3__security_and_prescriptions.sql` добавляет отзыв токенов, срок и число упаковок рецепта.

Чтобы изменить схему, добавьте новый файл, например `V4__add_allergies.sql`. Уже применённые файлы не меняйте: Flyway сравнивает контрольные суммы и не даст приложению запуститься.

### Таблицы

| Таблица | Что хранит |
|---|---|
| `users` | все пользователи: пациенты, врачи, администраторы |
| `doctors` | профиль врача: специальность, стаж, стоимость, рейтинг, подтверждён ли |
| `specialties` | справочник специальностей |
| `doctor_slots` | время, открытое врачом для записи |
| `appointments` | записи на приём, их статус, начало и конец консультации |
| `medical_records` | диагноз, заметки и рекомендации (зашифрованы) |
| `medicines` | справочник лекарств |
| `prescriptions` | рецепты: лекарство, число упаковок, срок действия |
| `orders`, `order_items` | заказы лекарств, их состав и рецепт, по которому отпущена позиция |
| `chat_messages` | переписка по приёму |
| `notifications` | уведомления |
| `reviews` | отзывы |

Отдельной таблицы пациентов нет: они хранятся в `users` с ролью `PATIENT`.

### Связи

```mermaid
erDiagram
    users ||--o| doctors : "профиль врача"
    specialties ||--o{ doctors : ""
    doctors ||--o{ doctor_slots : "расписание"
    users ||--o{ appointments : "пациент"
    doctors ||--o{ appointments : ""
    doctor_slots |o--o{ appointments : "не больше одной неотменённой"
    appointments ||--o| medical_records : ""
    appointments ||--o{ prescriptions : ""
    appointments ||--o{ chat_messages : ""
    appointments ||--o| reviews : ""
    medicines ||--o{ prescriptions : ""
    users ||--o{ orders : ""
    orders ||--o{ order_items : ""
    medicines ||--o{ order_items : ""
    prescriptions |o--o{ order_items : "расход рецепта"
    users ||--o{ notifications : ""
```

### Статусы записи

```mermaid
stateDiagram-v2
    [*] --> PENDING: пациент записался
    PENDING --> CONFIRMED: врач подтвердил
    CONFIRMED --> PENDING: пациент перенёс
    CONFIRMED --> IN_PROGRESS: врач начал
    IN_PROGRESS --> COMPLETED: врач завершил
    PENDING --> CANCELLED
    CONFIRMED --> CANCELLED
```

- Начать консультацию можно не раньше чем за 15 минут до приёма: `app.booking.start-minutes-before`.
- `AppointmentService.cancelExpired` каждые 5 минут отменяет записи, которые врач не подтвердил до начала приёма.
- При блокировке врача его записи со статусами PENDING и CONFIRMED отменяются, пациенты получают уведомления.

### Защита от двойной записи

1. `AppointmentService` блокирует строку слота (`SELECT … FOR UPDATE`) и проверяет, что он свободен.
2. Частичный уникальный индекс `uq_active_appointment_per_slot` не даёт базе сохранить вторую неотменённую запись на тот же слот.

`BookingTest` запускает восемь одновременных записей и проверяет, что успешна ровно одна.

### Другие одновременные действия

| Что защищено | Как |
|---|---|
| Пересечение записей пациента, превышение рецепта | блокировка строки пациента: `UserRepository.findByIdForUpdate` |
| Пересечение слотов врача | блокировка строки врача: `DoctorRepository.findByUserIdForUpdate` |
| Запись к врачу, которого в этот момент блокируют | разделяемая блокировка врача: `DoctorRepository.findByIdForShare` |
| Двойной заказ из одной корзины | `Cart.takeAll` забирает содержимое разом, `app.js` не отправляет форму повторно |

Блокировки берутся в порядке: пациент, слот, врач. Соблюдайте его в новом коде, иначе возможна взаимная блокировка.

### Расход рецепта

Каждая рецептурная позиция заказа ссылается на рецепт. Остаток (`Prescription.remaining`) база считает при чтении: число упаковок минус неотменённые заказы. Поэтому после отмены заказа упаковки возвращаются сами. Срок задаёт `app.pharmacy.prescription-valid-days`.

Резервное копирование описано в [README](../README.md#резервная-копия).

## 8. Безопасность

- **Роли.** `/patient/**`, `/doctor/**` и `/admin/**` доступны только своей роли. Правила заданы в `SecurityConfig`.
- **Сайт.** Вход через форму, сессия в cookie, защита от CSRF. JavaScript передаёт CSRF-токен в заголовке.
- **API** (`/api/**`). Без сессий, токен JWT на 1 час в заголовке `Authorization: Bearer …`. Роль и блокировка каждый раз читаются из базы, поэтому действуют сразу. Токен хранит номер `users.token_version`: при смене пароля, роли и блокировке номер растёт, и прежние токены не действуют.
- **Подбор пароля.** `LoginAttempts` разрешает 5 неудачных попыток на логин с одного адреса и 50 на адрес за 15 минут. Дальше API отвечает 429. Счётчики хранятся в памяти одного экземпляра. За прокси-сервером задайте `server.forward-headers-strategy=native`, иначе у всех посетителей будет один адрес.
- **Проверка врача.** Смена специальности снимает подтверждение, администратор проверяет врача заново.
- **Чужие данные.** Сервисы ищут запись сразу вместе с владельцем, например `findByIdAndPatientId`. Чужая запись неотличима от несуществующей: ответ 404.
- **Пароли.** Хранятся в виде хеша BCrypt.
- **Шифрование.** Диагноз, заметки и рекомендации хранятся в AES-256-GCM (`EncryptedStringConverter`). Рецепты и сообщения чата не шифруются.
- **XSS.** Thymeleaf экранирует вывод (`th:text`), чат вставляет сообщения через `textContent`. Заголовок Content-Security-Policy запрещает встроенные скрипты.
- **Секреты.** Пароли и ключи берутся из `.env` или переменных окружения. Файл `.env` не попадает в Git.

## 9. Сборка и запуск

Создание базы, файл `.env` и все настройки описаны в [README](../README.md#запуск). Команды выполняются в папке `telemedicine-system`:

| Команда | Что делает |
|---|---|
| `.\mvnw.cmd spring-boot:run` | запускает приложение |
| `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo"` | запускает с примерами данных |
| `.\mvnw.cmd verify` | собирает проект и выполняет тесты |
| `java -jar target\telemedicine-system-0.0.1-SNAPSHOT.jar` | запускает собранный файл |

После запуска приложение доступно по адресу <http://localhost:8080>.

### Запуск в IntelliJ IDEA

1. File → Open, выберите папку `doctor-sanarip`.
2. Если Maven не подключился, нажмите правой кнопкой на `telemedicine-system/pom.xml` → Add as Maven Project.
3. Укажите JDK 17 или новее: File → Project Structure → Project → SDK.
4. Создайте `telemedicine-system/.env` по образцу `.env.example`.
5. Откройте `TelemedicineSystemApplication` и нажмите зелёную стрелку.

Чтобы включить примеры данных, добавьте в настройках запуска переменную окружения `SPRING_PROFILES_ACTIVE=demo`.

### Если база недоступна во время работы

Сайт показывает страницу «Сервис временно недоступен» с кодом 503, API отвечает 503 в формате `application/problem+json`. Соединения ждут 5 секунд: `spring.datasource.hikari.connection-timeout`. Страница сбоя к базе не обращается (`WebConfig`).

### Если приложение не запускается

| Сообщение | Что сделать |
|---|---|
| `задайте ENCRYPTION_KEY не короче 16 символов` | создайте `.env` и заполните `ENCRYPTION_KEY` |
| `FATAL: database "doctor_sanarip" does not exist` | создайте базу `doctor_sanarip` |
| `password authentication failed for user` | проверьте `DB_USERNAME` и `DB_PASSWORD` |
| `Connection to localhost:5432 refused` | запустите службу PostgreSQL |
| `Port 8080 was already in use` | закройте другую программу или задайте `PORT` в `.env` |
| `Migration checksum mismatch` | верните изменённый файл миграции и сделайте новый |

Текст ошибок PostgreSQL может быть на русском, если так настроен сервер.

## 10. REST API

Полное описание с возможностью отправить запрос: <http://localhost:8080/swagger-ui.html>. Ошибки возвращаются в формате `application/problem+json`.

| Метод и путь | Роль | Действие |
|---|---|---|
| `POST /api/auth/login` | все | получить токен |
| `GET /api/me` | любая | текущий пользователь |
| `GET /api/doctors` | любая | поиск: `q`, `specialtyId`, `minRating`, `sort` |
| `GET /api/doctors/{id}` | любая | профиль врача |
| `GET /api/doctors/{id}/slots` | любая | свободное время |
| `GET /api/appointments` | пациент, врач | свои записи |
| `POST /api/appointments` | пациент | записаться: `{"slotId": 1}` |
| `POST /api/appointments/{id}/confirm` | врач | подтвердить |
| `POST /api/appointments/{id}/cancel` | пациент, врач | отменить |
| `GET /api/appointments/{id}/record` | пациент, врач | медицинская запись |
| `GET /api/prescriptions` | пациент | свои рецепты |

Пример для PowerShell с учётной записью из профиля `demo`:

```powershell
$body = @{ username = "patient"; password = "Demo12345" } | ConvertTo-Json
$token = (Invoke-RestMethod http://localhost:8080/api/auth/login -Method Post -ContentType "application/json" -Body $body).accessToken
Invoke-RestMethod http://localhost:8080/api/appointments -Headers @{ Authorization = "Bearer $token" }
```

## 11. Тесты

Тесты лежат в `telemedicine-system/src/test/java` и работают с настоящим PostgreSQL, который запускается на время проверки. Docker не нужен, рабочая база не затрагивается.

| Класс | Что проверяет |
|---|---|
| `BookingTest` | запись, перенос, отмена, одновременная запись |
| `ConsultationTest` | приём, шифрование, рецепты, аптека, чат, отзывы |
| `WebSecurityTest` | роли, CSRF, чужие данные, блокировка |
| `PagesTest` | все страницы открываются для каждой роли |
| `ApiTest` | токены и REST API |
| `LoginAttemptsTest` | лимит попыток входа |
| `DatabaseDownTest` | ответы сайта и API, когда база остановлена |

`IntegrationTest` запускает приложение и временную базу, `Fixtures` создаёт новых пользователей и слоты для каждого теста, `Parallel` запускает действия одновременно.

Один класс можно запустить отдельно:

```powershell
.\mvnw.cmd test "-Dtest=BookingTest"
```

GitHub выполняет `verify` для каждого pull request и после изменений в `main`.

## 12. Как добавить новую функцию

Удобный образец: отзывы. Это небольшая функция, которая проходит через все слои.

1. **Таблица.** Добавьте файл `V4__….sql` в `db/migration`. Образец: `reviews` в `V1__init.sql`.
2. **Сущность.** Опишите таблицу классом в `model`. Образец: `Review`.
3. **Запросы.** Создайте интерфейс в `repository`. Образец: `ReviewRepository`.
4. **Форма.** Добавьте класс в `dto` с проверкой полей. Образец: `ReviewForm`.
5. **Правила.** Напишите метод в `service` с `@Transactional`. Права проверяйте здесь: ищите запись вместе с владельцем. Образец: `ReviewService.add`.
6. **Страница.** Добавьте метод в `controller` и форму в шаблон. Новая страница подключает общий каркас так:

   ```html
   <html lang="ru" xmlns:th="http://www.thymeleaf.org"
         th:replace="~{fragments/layout :: page('Заголовок', ~{::#content})}">
   ```

7. **Тест.** Проверьте успешный случай и отказ. Образец: `ConsultationTest.reviewIsAllowedOnceAndOnlyAfterVisit`.
8. Выполните `.\mvnw.cmd verify`.

Форму отправляйте через `th:action`: Thymeleaf сам добавит CSRF-токен, без него сервер ответит 403.

## 13. Известные ограничения

- Оплата и видеосвязь: только страницы-заглушки.
- Чат опрашивает сервер раз в 3 секунды, WebSocket не используется.
- Корзина хранится в сессии и пропадает после выхода.
- Время везде местное для сервера, часовые пояса не учитываются.
- Восстановления пароля нет.
- Счётчики неудачных входов и сессии хранятся в памяти: приложение рассчитано на один экземпляр.
- Смена `ENCRYPTION_KEY` с перешифровкой старых записей не предусмотрена.
