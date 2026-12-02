-- Тестовые данные. Загружать после schema.sql в пустую БД.

BEGIN;

INSERT INTO professions (id, name) VALUES
    (1, 'java'),
    (2, 'python');

INSERT INTO skills (id, name, category, canonical_name) VALUES
    (1, 'Java', 'language', 'java'),
    (2, 'Python', 'language', 'python'),
    (3, 'Spring', 'framework', 'spring'),
    (4, 'Django', 'framework', 'django'),
    (5, 'SQL', 'database', 'sql'),
    (6, 'PostgreSQL', 'database', 'postgresql'),
    (7, 'Git', 'tool', 'git'),
    (8, 'Docker', 'tool', 'docker');

INSERT INTO skill_synonym_map (alias, canonical_name) VALUES
    ('джава', 'java'),
    ('питон', 'python'),
    ('spring boot', 'spring'),
    ('springboot', 'spring'),
    ('спринг', 'spring'),
    ('джанго', 'django'),
    ('postgres', 'postgresql'),
    ('постгрес', 'postgresql'),
    ('гит', 'git'),
    ('докер', 'docker');

INSERT INTO app_users (id, name, current_profession_id, current_grade, available_time_weekly, password_hash) VALUES
    (1, 'alex', 1, 'JUNIOR', 8,
     '$argon2id$v=19$m=19456,t=2,p=1$cf/eQpaw95iEjGB7aF00hA$rK9zqnnOPqg/UKJ68QJAOnZPVjik8mtdsYw4ECdoU5Y'),
    (2, 'maria', 1, 'MIDDLE', 10,
     '$argon2id$v=19$m=19456,t=2,p=1$Ox83xALpIdf7uAaPtoqyOA$86qDbbwNeCBOS8TDXjM45BXiUb0ujzqYh6Gt23Ild84'),
    (3, 'ivan', 2, 'MIDDLE', 6,
     '$argon2id$v=19$m=19456,t=2,p=1$tEX4LsW/5NR4m+dXF+eVSg$3stlV6HDSCJbnuj1BBxz99Cr9AlpeW/9czyLb5c0YXU'),
    (4, 'anna', 2, 'SENIOR', 12,
     '$argon2id$v=19$m=19456,t=2,p=1$jz+ngRJwxqb51wNxyuIZmw$i4JpP/u/TT0XCKJzfZcjohHgJrSHCc2aRdcfNrT2GBE');


INSERT INTO analysis_runs (id, profession_name, selected_grade, search_area, publication_period, vacancy_limit, started_at, found_vacancies, collected_unique, analyzed_success, status, error_info) VALUES
    (1, 'java', 'JUNIOR', 'Россия', '30 days', 3, NOW() - INTERVAL '1 day', 3, 3, 3, 'completed', NULL),
    (2, 'java', 'MIDDLE', 'Россия', '30 days', 3, NOW() - INTERVAL '1 day', 3, 3, 3, 'completed', NULL),
    (3, 'java', 'SENIOR', 'Россия', '30 days', 3, NOW() - INTERVAL '1 day', 3, 3, 3, 'completed', NULL),
    (4, 'python', 'JUNIOR', 'Россия', '30 days', 3, NOW() - INTERVAL '1 day', 3, 3, 3, 'completed', NULL),
    (5, 'python', 'MIDDLE', 'Россия', '30 days', 3, NOW() - INTERVAL '1 day', 3, 3, 3, 'completed', NULL),
    (6, 'python', 'SENIOR', 'Россия', '30 days', 3, NOW() - INTERVAL '1 day', 3, 3, 3, 'completed', NULL);

INSERT INTO vacancies (id, source_id, profession_id, analysis_run_id, name, description, published_at, url, area, employer, superjob_experience, grade, fetched_at, ai_status) VALUES
    (1, 'test_01', 1, 1, 'Junior Java Developer', 'Разработка небольших сервисов на Java, SQL-запросы и Git.', NOW() - INTERVAL '2 days', 'https://example.invalid/vacancies/1', 'Москва', 'Test Soft', 'NO_EXPERIENCE', 'JUNIOR', NOW() - INTERVAL '1 day', TRUE),
    (2, 'test_02', 1, 1, 'Java-разработчик (Junior)', 'Основы Java, знакомство со Spring Boot, работа с Git.', NOW() - INTERVAL '3 days', 'https://example.invalid/vacancies/2', 'Москва', 'Test Web', 'FROM_ONE_YEAR', 'JUNIOR', NOW() - INTERVAL '1 day', TRUE),
    (3, 'test_03', 1, 1, 'Junior Java Backend Developer', 'Разработка на Java, основы SQL и PostgreSQL.', NOW() - INTERVAL '4 days', 'https://example.invalid/vacancies/3', 'Москва', 'Test Data', 'NO_EXPERIENCE', 'JUNIOR', NOW() - INTERVAL '1 day', TRUE),

    (4, 'test_04', 1, 2, 'Middle Java Developer', 'Разработка сервисов Java и Spring Boot, SQL, Git.', NOW() - INTERVAL '5 days', 'https://example.invalid/vacancies/4', 'Москва', 'Test Soft', 'FROM_THREE_YEARS', 'MIDDLE', NOW() - INTERVAL '1 day', TRUE),
    (5, 'test_05', 1, 2, 'Java Backend Developer', 'Java, Spring, PostgreSQL. Опыт работы с Docker приветствуется.', NOW() - INTERVAL '6 days', 'https://example.invalid/vacancies/5', 'Москва', 'Test Web', 'FROM_THREE_YEARS', 'MIDDLE', NOW() - INTERVAL '1 day', TRUE),
    (6, 'test_06', 1, 2, 'Java Software Engineer', 'Серверная разработка на Java и Spring, SQL-запросы и PostgreSQL.', NOW() - INTERVAL '7 days', 'https://example.invalid/vacancies/6', 'Москва', 'Test Data', 'FROM_THREE_YEARS', 'MIDDLE', NOW() - INTERVAL '1 day', TRUE),

    (7, 'test_07', 1, 3, 'Senior Java Developer', 'Проектирование сервисов на Java и Spring, PostgreSQL, Docker и Git.', NOW() - INTERVAL '2 days', 'https://example.invalid/vacancies/7', 'Москва', 'Test Soft', 'FROM_SIX_YEARS', 'SENIOR', NOW() - INTERVAL '1 day', TRUE),
    (8, 'test_08', 1, 3, 'Senior Java Backend Developer', 'Архитектура Java-сервисов на Spring, оптимизация SQL и PostgreSQL, Docker.', NOW() - INTERVAL '3 days', 'https://example.invalid/vacancies/8', 'Москва', 'Test Web', 'FROM_SIX_YEARS', 'SENIOR', NOW() - INTERVAL '1 day', TRUE),
    (9, 'test_09', 1, 3, 'Lead Java Developer', 'Поддержка и развитие Java/Spring-платформы, SQL, PostgreSQL, Git.', NOW() - INTERVAL '4 days', 'https://example.invalid/vacancies/9', 'Москва', 'Test Data', 'FROM_SIX_YEARS', 'SENIOR', NOW() - INTERVAL '1 day', TRUE),

    (10, 'test_10', 2, 4, 'Junior Python Developer', 'Разработка скриптов на Python, основы SQL и Git.', NOW() - INTERVAL '5 days', 'https://example.invalid/vacancies/10', 'Москва', 'Test Soft', 'NO_EXPERIENCE', 'JUNIOR', NOW() - INTERVAL '1 day', TRUE),
    (11, 'test_11', 2, 4, 'Python-разработчик (Junior)', 'Разработка на Python, знакомство с Django, Git.', NOW() - INTERVAL '6 days', 'https://example.invalid/vacancies/11', 'Москва', 'Test Web', 'FROM_ONE_YEAR', 'JUNIOR', NOW() - INTERVAL '1 day', TRUE),
    (12, 'test_12', 2, 4, 'Junior Python Backend Developer', 'Основы Python и Django, простые SQL-запросы.', NOW() - INTERVAL '7 days', 'https://example.invalid/vacancies/12', 'Москва', 'Test Data', 'NO_EXPERIENCE', 'JUNIOR', NOW() - INTERVAL '1 day', TRUE),

    (13, 'test_13', 2, 5, 'Middle Python Developer', 'Разработка Python/Django-сервисов, SQL и PostgreSQL.', NOW() - INTERVAL '2 days', 'https://example.invalid/vacancies/13', 'Москва', 'Test Soft', 'FROM_THREE_YEARS', 'MIDDLE', NOW() - INTERVAL '1 day', TRUE),
    (14, 'test_14', 2, 5, 'Python Backend Developer', 'Python и Django, работа с SQL, командная разработка с Git.', NOW() - INTERVAL '3 days', 'https://example.invalid/vacancies/14', 'Москва', 'Test Web', 'FROM_THREE_YEARS', 'MIDDLE', NOW() - INTERVAL '1 day', TRUE),
    (15, 'test_15', 2, 5, 'Python Software Engineer', 'Python, Django, PostgreSQL. Знание Docker желательно.', NOW() - INTERVAL '4 days', 'https://example.invalid/vacancies/15', 'Москва', 'Test Data', 'FROM_THREE_YEARS', 'MIDDLE', NOW() - INTERVAL '1 day', TRUE),

    (16, 'test_16', 2, 6, 'Senior Python Developer', 'Архитектура Python/Django-приложений, PostgreSQL, Docker, Git.', NOW() - INTERVAL '5 days', 'https://example.invalid/vacancies/16', 'Москва', 'Test Soft', 'FROM_SIX_YEARS', 'SENIOR', NOW() - INTERVAL '1 day', TRUE),
    (17, 'test_17', 2, 6, 'Senior Python Backend Developer', 'Проектирование Django-сервисов, Python, оптимизация SQL и PostgreSQL, Docker.', NOW() - INTERVAL '6 days', 'https://example.invalid/vacancies/17', 'Москва', 'Test Web', 'FROM_SIX_YEARS', 'SENIOR', NOW() - INTERVAL '1 day', TRUE),
    (18, 'test_18', 2, 6, 'Lead Python Developer', 'Развитие Python/Django-платформы, SQL, PostgreSQL и Git.', NOW() - INTERVAL '7 days', 'https://example.invalid/vacancies/18', 'Москва', 'Test Data', 'FROM_SIX_YEARS', 'SENIOR', NOW() - INTERVAL '1 day', TRUE);

INSERT INTO vacancy_skills (vacancy_id, skill_id, need, level, confidence) VALUES
    (1, 1, 'required', 2, 0.95),
    (1, 5, 'required', 2, 0.95),
    (1, 7, 'required', 2, 0.95),
    (2, 1, 'required', 2, 0.95),
    (2, 3, 'nice', 1, 0.85),
    (2, 7, 'required', 2, 0.95),
    (3, 1, 'required', 2, 0.95),
    (3, 5, 'required', 2, 0.95),
    (3, 6, 'nice', 1, 0.85),
    (4, 1, 'required', 4, 0.95),
    (4, 3, 'required', 4, 0.95),
    (4, 5, 'required', 3, 0.95),
    (4, 7, 'required', 3, 0.95),
    (5, 1, 'required', 4, 0.95),
    (5, 3, 'required', 4, 0.95),
    (5, 6, 'required', 3, 0.95),
    (5, 8, 'nice', 3, 0.85),
    (6, 1, 'required', 4, 0.95),
    (6, 3, 'required', 4, 0.95),
    (6, 5, 'required', 3, 0.95),
    (6, 6, 'required', 3, 0.95),
    (7, 1, 'required', 6, 0.95),
    (7, 3, 'required', 5, 0.95),
    (7, 6, 'required', 5, 0.95),
    (7, 8, 'required', 4, 0.95),
    (7, 7, 'required', 4, 0.95),
    (8, 1, 'required', 6, 0.95),
    (8, 3, 'required', 5, 0.95),
    (8, 5, 'required', 4, 0.95),
    (8, 6, 'required', 5, 0.95),
    (8, 8, 'required', 4, 0.95),
    (9, 1, 'required', 6, 0.95),
    (9, 3, 'required', 5, 0.95),
    (9, 5, 'required', 4, 0.95),
    (9, 6, 'required', 5, 0.95),
    (9, 7, 'required', 4, 0.95),
    (10, 2, 'required', 2, 0.95),
    (10, 5, 'required', 2, 0.95),
    (10, 7, 'required', 2, 0.95),
    (11, 2, 'required', 2, 0.95),
    (11, 4, 'nice', 1, 0.85),
    (11, 7, 'required', 2, 0.95),
    (12, 2, 'required', 2, 0.95),
    (12, 4, 'nice', 1, 0.85),
    (12, 5, 'required', 2, 0.95),
    (13, 2, 'required', 4, 0.95),
    (13, 4, 'required', 4, 0.95),
    (13, 5, 'required', 3, 0.95),
    (13, 6, 'required', 3, 0.95),
    (14, 2, 'required', 4, 0.95),
    (14, 4, 'required', 4, 0.95),
    (14, 5, 'required', 3, 0.95),
    (14, 7, 'required', 3, 0.95),
    (15, 2, 'required', 4, 0.95),
    (15, 4, 'required', 4, 0.95),
    (15, 6, 'required', 3, 0.95),
    (15, 8, 'nice', 3, 0.85),
    (16, 2, 'required', 6, 0.95),
    (16, 4, 'required', 5, 0.95),
    (16, 6, 'required', 5, 0.95),
    (16, 8, 'required', 4, 0.95),
    (16, 7, 'required', 4, 0.95),
    (17, 2, 'required', 6, 0.95),
    (17, 4, 'required', 5, 0.95),
    (17, 5, 'required', 4, 0.95),
    (17, 6, 'required', 5, 0.95),
    (17, 8, 'required', 4, 0.95),
    (18, 2, 'required', 6, 0.95),
    (18, 4, 'required', 5, 0.95),
    (18, 5, 'required', 4, 0.95),
    (18, 6, 'required', 5, 0.95),
    (18, 7, 'required', 4, 0.95);

INSERT INTO profession_profiles (id, profession_id, grade, sample_size, computed_at, low_data) VALUES
    (1, 1, 'JUNIOR', 3, NOW(), FALSE),
    (2, 1, 'MIDDLE', 3, NOW(), FALSE),
    (3, 1, 'SENIOR', 3, NOW(), FALSE),
    (4, 2, 'JUNIOR', 3, NOW(), FALSE),
    (5, 2, 'MIDDLE', 3, NOW(), FALSE),
    (6, 2, 'SENIOR', 3, NOW(), FALSE);

INSERT INTO profession_profile_skills (profile_id, skill_id, weight, required_level) VALUES
    (1, 1, 1.00, 2),
    (1, 3, 0.33, 1),
    (1, 5, 0.67, 2),
    (1, 6, 0.33, 1),
    (1, 7, 0.67, 2),
    (2, 1, 1.00, 4),
    (2, 3, 1.00, 4),
    (2, 5, 0.67, 3),
    (2, 6, 0.67, 3),
    (2, 7, 0.33, 3),
    (2, 8, 0.33, 3),
    (3, 1, 1.00, 6),
    (3, 3, 1.00, 5),
    (3, 5, 0.67, 4),
    (3, 6, 1.00, 5),
    (3, 7, 0.67, 4),
    (3, 8, 0.67, 4),
    (4, 2, 1.00, 2),
    (4, 4, 0.67, 1),
    (4, 5, 0.67, 2),
    (4, 7, 0.67, 2),
    (5, 2, 1.00, 4),
    (5, 4, 1.00, 4),
    (5, 5, 0.67, 3),
    (5, 6, 0.67, 3),
    (5, 7, 0.33, 3),
    (5, 8, 0.33, 3),
    (6, 2, 1.00, 6),
    (6, 4, 1.00, 5),
    (6, 5, 0.67, 4),
    (6, 6, 1.00, 5),
    (6, 7, 0.67, 4),
    (6, 8, 0.67, 4);

INSERT INTO user_skills (user_id, skill_id, level, source, test_level, test_at, updated_at) VALUES
    (1, 1, 2, 'test', 2, NOW() - INTERVAL '1 day', NOW()),
    (1, 3, 1, 'manual', NULL, NULL, NOW()),
    (1, 5, 1, 'manual', NULL, NULL, NOW()),
    (1, 7, 2, 'manual', NULL, NULL, NOW()),
    (2, 1, 4, 'manual', NULL, NULL, NOW()),
    (2, 3, 3, 'manual', NULL, NULL, NOW()),
    (2, 5, 3, 'ai', NULL, NULL, NOW()),
    (2, 6, 2, 'ai', NULL, NULL, NOW()),
    (2, 7, 3, 'manual', NULL, NULL, NOW()),
    (2, 8, 2, 'manual', NULL, NULL, NOW()),
    (3, 2, 4, 'test', 4, NOW() - INTERVAL '1 day', NOW()),
    (3, 4, 3, 'manual', NULL, NULL, NOW()),
    (3, 5, 3, 'ai', NULL, NULL, NOW()),
    (3, 6, 2, 'manual', NULL, NULL, NOW()),
    (3, 7, 3, 'manual', NULL, NULL, NOW()),
    (4, 2, 5, 'manual', NULL, NULL, NOW()),
    (4, 4, 5, 'manual', NULL, NULL, NOW()),
    (4, 5, 4, 'manual', NULL, NULL, NOW()),
    (4, 6, 4, 'manual', NULL, NULL, NOW()),
    (4, 7, 4, 'manual', NULL, NULL, NOW()),
    (4, 8, 3, 'manual', NULL, NULL, NOW());

INSERT INTO test_question (id, skill_id, level, question, options, correct_index, explanation, topic, source, created_at) VALUES
    (1, 1, 2, 'Как объявить целочисленную переменную в Java?', '["int x = 5;", "integer x = 5;", "number x = 5;", "x := 5;"]', 0, 'Тип int хранит целые числа.', 'Типы данных', 'bank', NOW() - INTERVAL '2 days'),
    (2, 1, 2, 'Какой оператор используется для создания объекта?', '["class", "new", "return", "static"]', 1, 'new создаёт экземпляр класса.', 'ООП', 'bank', NOW() - INTERVAL '2 days'),
    (3, 2, 4, 'Какое выражение создаёт генератор?', '["[x for x in range(5)]", "(x for x in range(5))", "list(range(5))", "{x for x in range(5)}"]', 1, 'Генератор вычисляет элементы по мере необходимости.', 'Генераторы', 'bank', NOW() - INTERVAL '2 days'),
    (4, 2, 4, 'Какой метод словаря позволяет задать значение по умолчанию?', '["append()", "sort()", "get()", "extend()"]', 2, 'dict.get(key, default) возвращает default, если ключ отсутствует.', 'Словари', 'bank', NOW() - INTERVAL '2 days'),
    (5, 3, 3, 'Какая аннотация Spring обозначает класс контроллера REST?', '["@Repository", "@RestController", "@Configuration", "@Bean"]', 1, '@RestController объединяет @Controller и @ResponseBody.', 'Spring MVC', 'bank', NOW() - INTERVAL '2 days'),
    (6, 4, 3, 'Как в Django обычно описывается структура данных?', '["В модели", "В URL", "В шаблоне", "В middleware"]', 0, 'Модели Django определяют поля и связи данных.', 'Модели', 'bank', NOW() - INTERVAL '2 days'),
    (7, 5, 3, 'Какой оператор SQL позволяет фильтровать группы после агрегации?', '["ORDER BY", "WHERE", "HAVING", "LIMIT"]', 2, 'HAVING применяется к группам после GROUP BY.', 'Агрегация', 'bank', NOW() - INTERVAL '2 days'),
    (8, 6, 3, 'Какая команда завершает транзакцию с сохранением изменений?', '["ROLLBACK", "COMMIT", "BEGIN", "SELECT"]', 1, 'COMMIT фиксирует изменения транзакции.', 'Транзакции', 'bank', NOW() - INTERVAL '2 days'),
    (9, 7, 2, 'Какая команда Git создаёт коммит с сообщением?', '["git status", "git add", "git log", "git commit -m \"message\""]', 3, 'git commit фиксирует изменения в индексе.', 'Основы Git', 'bank', NOW() - INTERVAL '2 days'),
    (10, 8, 3, 'Какая команда запускает контейнер из образа?', '["docker run", "docker build", "docker images", "docker ps"]', 0, 'docker run создаёт и запускает контейнер.', 'Контейнеры', 'bank', NOW() - INTERVAL '2 days');

INSERT INTO test_attempt (id, user_id, skill_id, target_level, level_from, level_to, started_at, finished_at, correct, total, test_level, status) VALUES
    (1, 1, 1, 2, 2, 2, NOW() - INTERVAL '1 day 10 minutes', NOW() - INTERVAL '1 day', 2, 2, 2, 'completed'),
    (2, 3, 2, 4, 4, 4, NOW() - INTERVAL '1 day 10 minutes', NOW() - INTERVAL '1 day', 2, 2, 4, 'completed');

INSERT INTO test_answer (attempt_id, question_id, chosen_option, is_correct) VALUES
    (1, 1, 0, TRUE),
    (1, 2, 1, TRUE),
    (2, 3, 1, TRUE),
    (2, 4, 2, TRUE);

SELECT setval(pg_get_serial_sequence('professions', 'id'), (SELECT MAX(id) FROM professions));
SELECT setval(pg_get_serial_sequence('skills', 'id'), (SELECT MAX(id) FROM skills));
SELECT setval(pg_get_serial_sequence('app_users', 'id'), (SELECT MAX(id) FROM app_users));
SELECT setval(pg_get_serial_sequence('analysis_runs', 'id'), (SELECT MAX(id) FROM analysis_runs));
SELECT setval(pg_get_serial_sequence('vacancies', 'id'), (SELECT MAX(id) FROM vacancies));
SELECT setval(pg_get_serial_sequence('profession_profiles', 'id'), (SELECT MAX(id) FROM profession_profiles));
SELECT setval(pg_get_serial_sequence('test_question', 'id'), (SELECT MAX(id) FROM test_question));
SELECT setval(pg_get_serial_sequence('test_attempt', 'id'), (SELECT MAX(id) FROM test_attempt));

COMMIT;
