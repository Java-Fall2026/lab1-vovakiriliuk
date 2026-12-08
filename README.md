# Лабораторна робота №7 — REST API на сервлетах (Jetty 12), валідація, фільтри та паралельність

## Опис реалізації

- **Вбудований сервер (`ua.realestate.web.ApiServer`)**:
  - Запускає Jetty 12 (`jetty-ee10-servlet`) без зовнішніх веб-фреймворків.
  - Порт читається з `src/main/resources/app.properties` (`server.port`); порт `0` дозволяє ОС обрати будь-який вільний порт (`port()` повертає фактичний порт).
- **Сервлети (`ua.realestate.web.servlet`)**:
  - `PropertyServlet` (`/api/properties/*`) та `LeaseContractServlet` (`/api/contracts/*`) напряму успадковують `HttpServlet` і приймають свій репозиторій через конструктор.
  - Підтримують `GET` (колекція, пошук за identity, агрегація `/stats`), `POST` (`201 Created` + заголовок `Location`), `PUT` (`200 OK`, перевірка збігу identity у шляху та тілі), `DELETE` (`204 No Content`).
  - Колекційний `GET` підтримує сортування (`sort`, `order` через `findAllSorted` і `SortOrder`), доменні фільтри з ЛР5 (`type`, `minRent`, `maxRent`, `address` для `Property`; `status`, `minDeposit`, `tenant` для `LeaseContract`) та пагінацію (`limit`, `offset`).
- **JSON, валідація та помилки (`ua.realestate.web`)**:
  - Налаштування Jackson винесено в `JacksonConfig` і використовується спільно у `FileStorage<T>` та `JsonSupport`.
  - `JsonSupport.readValid` перевіряє `Content-Type: application/json`, десеріалізує JSON і запускає той самий Jakarta `Validator`, що й `DataLoader` (включно з `@ValidLeasePeriod`), повертаючи всі порушення.
  - `ErrorHandlingFilter` — єдина точка перетворення виключень у JSON-відповідь формату `ApiError` (коди `400`, `404`, `405`, `409`, `415`, `500`) без stack trace назовні.
  - `RequestLoggingFilter` логує метод, шлях, статус і тривалість кожного запиту (`INFO` для `< 400`, `WARN` для `4xx`, `ERROR` для `5xx`).

## Поведінка з невідомими полями та параметрами

- **Невідомі поля в JSON-тілі**: у `JacksonConfig` залишено увімкненою стандартну опцію `FAIL_ON_UNKNOWN_PROPERTIES`. Якщо клієнт надсилає невідоме поле, Jackson кидає `UnrecognizedPropertyException`, яке `JsonSupport` перетворює на `BadRequestException` (`400 Bad Request`). Це гарантує строгий контракт API й не дозволяє мовчки ігнорувати одруківки в іменах полів.
- **Невідомі query-параметри**: `QueryParams.validateAllowed(...)` перевіряє всі передані параметри запиту проти білого списку дозволених параметрів для конкретного ресурсу. Невідомий параметр одразу дає `400 Bad Request` (`ApiError`), щоб клієнт не отримував невідфільтровану вибірку через помилку в назві параметра.

## Потокобезпека репозиторію при паралельних запитах

- У `GenericRepository<T>` внутрішню мапу змінено з `LinkedHashMap` на `ConcurrentHashMap<String, T>`.
- Операція додавання (`add` / `addIfAbsent`) використовує атомарний метод `storage.putIfAbsent(identity, item)`:
  - за одночасного надходження двох `POST`-запитів з однаковою `identity` рівно один потік отримує `null` і успішно додає сутність (`201 Created`);
  - другий потік отримує вже наявне значення й негайно кидає `DuplicateIdentityException`, яке `ErrorHandlingFilter` перетворює на `409 Conflict`.
- Операція оновлення (`replace`) використовує атомарний `storage.replace(identity, item)`, що виключає race condition між перевіркою наявності та записом.
