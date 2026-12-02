package navigator.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseConfig {

    private static final String URL =
            env("DB_URL", "jdbc:postgresql://localhost:5432/career_navigator");

    private static final String USER = env("DB_USER", "postgres");

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, password());
    }

    public static String url() {
        return URL;
    }

    public static String user() {
        return USER;
    }

    public static String password() {
        return env("DB_PASSWORD", "postgres");
    }

    public static void ensureSchema() throws SQLException {
        try (Connection connection = getConnection();
             Statement statement = connection.createStatement()) {

            boolean hasTables;
            boolean hasPasswordHash;
            try (ResultSet rs = statement.executeQuery("""
                    SELECT to_regclass('public.skills') IS NOT NULL,
                           EXISTS (
                               SELECT 1 FROM information_schema.columns
                               WHERE table_schema = 'public'
                                 AND table_name = 'app_users'
                                 AND column_name = 'password_hash'
                           )
                    """)) {
                rs.next();
                hasTables = rs.getBoolean(1);
                hasPasswordHash = rs.getBoolean(2);
            }

            if (!hasTables) {
                statement.execute(readSchemaScript());
            } else if (!hasPasswordHash) {
                statement.execute("ALTER TABLE app_users ADD COLUMN IF NOT EXISTS password_hash TEXT");
            }

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS skill_synonym_map (
                        alias TEXT PRIMARY KEY,
                        canonical_name TEXT NOT NULL
                    )
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS test_question (
                        id SERIAL PRIMARY KEY,
                        skill_id INTEGER NOT NULL REFERENCES skills(id) ON DELETE CASCADE,
                        level INTEGER NOT NULL CHECK (level >= 1 AND level <= 6),
                        question TEXT NOT NULL,
                        options TEXT NOT NULL,
                        correct_index INTEGER NOT NULL CHECK (correct_index >= 0 AND correct_index <= 3),
                        explanation TEXT NOT NULL,
                        topic TEXT NOT NULL,
                        source TEXT NOT NULL CHECK (source IN ('ai', 'bank')),
                        created_at TIMESTAMP NOT NULL DEFAULT NOW()
                    )
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS test_attempt (
                        id SERIAL PRIMARY KEY,
                        user_id INTEGER NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
                        skill_id INTEGER NOT NULL REFERENCES skills(id) ON DELETE CASCADE,
                        target_level INTEGER NOT NULL CHECK (target_level >= 1 AND target_level <= 6),
                        level_from INTEGER NOT NULL CHECK (level_from >= 1 AND level_from <= 6),
                        level_to INTEGER NOT NULL CHECK (level_to >= 1 AND level_to <= 6),
                        started_at TIMESTAMP NOT NULL DEFAULT NOW(),
                        finished_at TIMESTAMP,
                        correct INTEGER NOT NULL DEFAULT 0,
                        total INTEGER NOT NULL DEFAULT 0,
                        test_level INTEGER CHECK (test_level >= 0 AND test_level <= 6),
                        status TEXT NOT NULL DEFAULT 'in_progress' CHECK (status IN ('in_progress', 'completed', 'abandoned'))
                    )
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS test_answer (
                        attempt_id INTEGER NOT NULL REFERENCES test_attempt(id) ON DELETE CASCADE,
                        question_id INTEGER NOT NULL REFERENCES test_question(id) ON DELETE CASCADE,
                        chosen_option INTEGER CHECK (chosen_option >= 0 AND chosen_option <= 3),
                        is_correct BOOLEAN NOT NULL,
                        PRIMARY KEY (attempt_id, question_id)
                    )
                    """);

            statement.execute("""
                   CREATE TABLE IF NOT EXISTS learning_plans (
                                                                 user_id INTEGER PRIMARY KEY REFERENCES app_users(id) ON DELETE CASCADE,
                       role_id TEXT NOT NULL,
                       grade TEXT NOT NULL CHECK (grade IN ('JUNIOR', 'MIDDLE', 'SENIOR')),
                       schedule_id TEXT NOT NULL,
                       schedule_title TEXT NOT NULL,
                       sessions_per_week INTEGER NOT NULL CHECK (sessions_per_week > 0),
                       minutes_per_session INTEGER NOT NULL CHECK (minutes_per_session > 0),
                       plan_json JSONB NOT NULL,
                       updated_at TIMESTAMP NOT NULL DEFAULT NOW()
                       );
                   """);

            statement.execute("""
                  INSERT INTO professions (name) VALUES
                    ('Java-разработчик'),
                    ('Python-разработчик'),
                    ('C#-разработчик'),
                    ('C++ разработчик'),
                    ('Go-разработчик'),
                    ('Kotlin-разработчик'),
                    ('Frontend-разработчик'),
                    ('Backend-разработчик'),
                    ('Android-разработчик'),
                    ('1С-программист'),
                    ('Аналитик данных'),
                    ('Data Scientist'),
                    ('Data Engineer'),
                    ('ML-инженер'),
                    ('BI-аналитик'),
                    ('DevOps-инженер'),
                    ('Системный администратор'),
                    ('Инженер по информационной безопасности'),
                    ('UX/UI-дизайнер')
                    ON CONFLICT (name) DO NOTHING;
                  """) ; 

            try {
                statement.execute("""
                        CREATE UNIQUE INDEX IF NOT EXISTS skills_canonical_name_uq
                        ON skills (canonical_name)
                        """);
            } catch (SQLException e) {
                System.err.println("Предупреждение: не удалось создать уникальный индекс "
                        + "skills.canonical_name (" + e.getMessage() + "). "
                        + "Удалите дубли в таблице skills — иначе анализ вакансий не сможет "
                        + "сохранять навыки.");
            }
        }
    }

    private static String readSchemaScript() {
        try (InputStream in = DatabaseConfig.class.getResourceAsStream("/schema.sql")) {
            if (in == null) {
                throw new IllegalStateException("Не найден ресурс schema.sql");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось прочитать schema.sql", e);
        }
    }

    private static String env(String name, String defaultValue) {
        String value = EnvConfig.get(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
