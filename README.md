# AI Career navigator

Консольное приложение для выбора профессии, оценки навыков и составления плана обучения. Вакансии загружаются из SuperJob, а для разбора требований и генерации учебных материалов используется GigaChatAPI.


## Что понадобится

- JDK 21 и Maven. (Команда `mvn -v` покажет, какую Java использует Maven)
- Docker с Docker Compose. Все команды ниже запускайте из папки с `pom.xml` и `docker-compose.yml`.


## Запуск

1. Поднимите PostgreSQL и проверьте, что он принимает подключения.

   ```sh
   docker compose up -d postgres
   docker compose exec -T postgres pg_isready -h 127.0.0.1 -U postgres -d career_navigator
   ```

2. Создайте `.env` из шаблона, если его ещё нет. Для поиска вакансий и функций GigaChat подставьте свои ключи.

   ```sh
   test -f .env || cp .env.example .env
   ```
3. Скомпилируйте и запустите приложение.

   ```sh
   mvn compile exec:java -Dexec.mainClass=navigator.Main
   ```

### Настройки `.env`

Приложение само читает `.env` из папки запуска. Если та же переменная задана в окружении процесса, используется её значение. Шаблон находится в [`.env.example`](.env.example)

| Переменная | Значение |
| --- | --- |
| `DB_URL` | По умолчанию `jdbc:postgresql://localhost:5432/career_navigator`. Укажите свой JDBC URL, если PostgreSQL запущен отдельно. |
| `DB_USER`, `DB_PASSWORD` | Пользователь и пароль PostgreSQL. В локальном Compose оба значения — `postgres`. |
| `SUPERJOB_API_KEY` | Ключ приложения SuperJob для поиска вакансий. |
| `GIGACHAT_AUTH_KEY` | Ключ авторизации GigaChat в Base64. Приложение добавляет префикс `Basic` само. Оканчивается на == |
| `GIGACHAT_MODEL`, `GIGACHAT_SCOPE` | По умолчанию `GigaChat` и `GIGACHAT_API_PERS`. |
| `GIGACHAT_INSECURE_SSL` | Значение `true` отключает проверку сертификатов GigaChat. Может быть необходимо если не установлен сертификат Минцифры. |
