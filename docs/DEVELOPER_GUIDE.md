# Руководство программиста

Как запустить проект, описано в [README](../README.md).

## Устройство кода

Код лежит в `telemedicine-system/src/main/java/com/telemedicine/system`.

| Пакет | Назначение |
|---|---|
| `controller` | страницы сайта (Thymeleaf) |
| `controller.api` | REST API |
| `service` | бизнес-правила, транзакции, проверка доступа к данным |
| `repository` | запросы к базе (Spring Data JPA) |
| `model` | сущности и перечисления |
| `dto` | формы с проверкой полей, ответы API |
| `security` | вход, токены, шифрование |
| `config` | настройки безопасности и Swagger, начальные данные |
| `exception` | `BusinessException` (нарушено правило), `NotFoundException` |

Контроллеры не содержат правил: они принимают форму, вызывают сервис и выбирают страницу. Сайт и API используют одни и те же сервисы, поэтому правила у них общие.

Шаблоны лежат в `resources/templates`, общий каркас в `fragments/layout.html`. Стили и скрипты лежат в `resources/static`, внешних библиотек и шрифтов нет.

## База данных

Схему создаёт Flyway из `resources/db/migration`. Hibernate только сверяет сущности с таблицами (`ddl-auto=validate`). Чтобы изменить схему, добавьте новый файл, например `V3__add_allergies.sql`. Уже применённые файлы не меняйте: Flyway откажется запускаться.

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

### Защита от двойной записи

1. `AppointmentService` блокирует строку слота (`SELECT … FOR UPDATE`) и проверяет, что он свободен.
2. Частичный уникальный индекс `uq_active_appointment_per_slot` не даёт базе сохранить вторую неотменённую запись на тот же слот.

`BookingTest` запускает восемь одновременных записей и проверяет, что успешна ровно одна.

## Безопасность

- **Сайт:** вход через форму, сессия в cookie, защита от CSRF. JavaScript передаёт CSRF-токен в заголовке.
- **API** (`/api/**`): без сессий, токен JWT на 1 час в заголовке `Authorization: Bearer …`. Роль и блокировка каждый раз читаются из базы, поэтому действуют сразу.
- **Доступ к чужим данным:** сервисы ищут запись сразу вместе с владельцем (`findByIdAndPatientId`). Чужая запись неотличима от несуществующей: ответ 404.
- **Шифрование:** диагноз, заметки и рекомендации хранятся в AES-256-GCM (`EncryptedStringConverter`). Рецепты и сообщения чата не шифруются.
- **XSS:** Thymeleaf экранирует вывод (`th:text`), чат вставляет сообщения через `textContent`. Заголовок Content-Security-Policy запрещает встроенные скрипты.
- **Пароли:** BCrypt.

## REST API

Полное описание: `/swagger-ui.html`. Ошибки возвращаются в формате `application/problem+json`.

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

Пример для PowerShell:

```powershell
$body = @{ username = "patient"; password = "Demo12345" } | ConvertTo-Json
$token = (Invoke-RestMethod http://localhost:8080/api/auth/login -Method Post -ContentType "application/json" -Body $body).accessToken
Invoke-RestMethod http://localhost:8080/api/appointments -Headers @{ Authorization = "Bearer $token" }
```

## Тесты

Тесты лежат в `src/test/java` и работают с настоящим PostgreSQL, который запускается на время проверки.

| Класс | Что проверяет |
|---|---|
| `BookingTest` | запись, перенос, отмена, одновременная запись |
| `ConsultationTest` | приём, шифрование, рецепты, аптека, чат, отзывы |
| `WebSecurityTest` | роли, CSRF, чужие данные, блокировка |
| `PagesTest` | все страницы открываются для каждой роли |
| `ApiTest` | токены и REST API |

`IntegrationTest` запускает приложение и временную базу, `Fixtures` создаёт новых пользователей и слоты для каждого теста.

## Известные ограничения

- Оплата и видеосвязь: только страницы-заглушки.
- Чат опрашивает сервер раз в несколько секунд, WebSocket не используется.
- Корзина хранится в сессии и пропадает после выхода.
- Время везде местное для сервера, часовые пояса не учитываются.
- Ограничения числа попыток входа нет.
- Смена `ENCRYPTION_KEY` с перешифровкой старых записей не предусмотрена.
