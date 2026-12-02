package navigator.testing;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import navigator.config.DatabaseConfig;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public class PostgresTestRepository implements TestRepository {

    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {};
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public List<TestQuestion> findUnseenQuestions(long userId, long skillId, int level, int limit) {
        String sql = """
                SELECT id, skill_id, level, question, options, correct_index, explanation, topic, source
                FROM test_question
                WHERE skill_id = ?
                  AND level = ?
                  AND id NOT IN (
                      SELECT ta.question_id
                      FROM test_answer ta
                      JOIN test_attempt att ON att.id = ta.attempt_id
                      WHERE att.user_id = ?
                  )
                ORDER BY RANDOM()
                LIMIT ?
                """;

        List<TestQuestion> result = new ArrayList<>();
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, skillId);
            statement.setInt(2, level);
            statement.setLong(3, userId);
            statement.setInt(4, limit);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    result.add(readQuestion(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось загрузить новые вопросы теста", e);
        }
    }

    @Override
    public List<TestQuestion> findSeenQuestions(
            long userId,
            long skillId,
            int level,
            Set<Long> excludeIds,
            int limit
    ) {
        if (limit <= 0) {
            return List.of();
        }
        String sql = """
                SELECT id, skill_id, level, question, options, correct_index, explanation, topic, source
                FROM test_question
                WHERE skill_id = ? AND level = ?
                ORDER BY RANDOM()
                """;

        List<TestQuestion> result = new ArrayList<>();
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, skillId);
            statement.setInt(2, level);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next() && result.size() < limit) {
                    long id = rs.getLong("id");
                    if (!excludeIds.contains(id)) {
                        result.add(readQuestion(rs));
                    }
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось загрузить запасные вопросы теста", e);
        }
    }

    @Override
    public List<String> findExistingQuestionTexts(long skillId, int limit) {
        String sql = """
                SELECT question
                FROM test_question
                WHERE skill_id = ?
                ORDER BY created_at DESC, id DESC
                LIMIT ?
                """;

        List<String> texts = new ArrayList<>();
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, skillId);
            statement.setInt(2, limit);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    texts.add(rs.getString("question"));
                }
            }
            return texts;
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось загрузить существующие вопросы", e);
        }
    }

    @Override
    public List<TestQuestion> saveQuestions(long skillId, List<TestQuestion> questions, String source) {
        if (questions.isEmpty()) {
            return List.of();
        }
        String sql = """
                INSERT INTO test_question (skill_id, level, question, options, correct_index, explanation, topic, source)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """;

        List<TestQuestion> saved = new ArrayList<>();
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (TestQuestion q : questions) {
                statement.setLong(1, skillId);
                statement.setInt(2, q.level());
                statement.setString(3, q.question());
                statement.setString(4, writeOptions(q.options()));
                statement.setInt(5, q.correctIndex());
                statement.setString(6, q.explanation());
                statement.setString(7, q.topic());
                statement.setString(8, source);
                try (ResultSet rs = statement.executeQuery()) {
                    if (rs.next()) {
                        long id = rs.getLong("id");
                        saved.add(new TestQuestion(
                                id, skillId, q.level(), q.question(),
                                q.options(), q.correctIndex(), q.explanation(), q.topic(), source
                        ));
                    }
                }
            }
            return saved;
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось сохранить сгенерированные вопросы", e);
        }
    }

    @Override
    public void saveBankQuestionsIfAbsent(long skillId, List<TestQuestion> questions) {
        if (questions.isEmpty()) {
            return;
        }
        Set<String> existing = new HashSet<>();
        String selectSql = "SELECT LOWER(TRIM(question)) AS q FROM test_question WHERE skill_id = ?";
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement stmt = connection.prepareStatement(selectSql)) {
            stmt.setLong(1, skillId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    existing.add(rs.getString("q"));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось проверить банк вопросов", e);
        }

        List<TestQuestion> toInsert = new ArrayList<>();
        for (TestQuestion q : questions) {
            String key = q.question().trim().toLowerCase(Locale.ROOT);
            if (existing.add(key)) {
                toInsert.add(q);
            }
        }
        saveQuestions(skillId, toInsert, "bank");
    }

    @Override
    public long createAttempt(long userId, long skillId, int targetLevel, int levelFrom, int levelTo, int total) {
        String sql = """
                INSERT INTO test_attempt (user_id, skill_id, target_level, level_from, level_to, total, status)
                VALUES (?, ?, ?, ?, ?, ?, 'in_progress')
                RETURNING id
                """;
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, skillId);
            statement.setInt(3, targetLevel);
            statement.setInt(4, levelFrom);
            statement.setInt(5, levelTo);
            statement.setInt(6, total);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong("id");
                }
            }
            throw new SQLException("Не удалось создать попытку теста");
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось создать попытку теста", e);
        }
    }

    @Override
    public void saveAnswer(long attemptId, long questionId, Integer chosenOption, boolean isCorrect) {
        String sql = """
                INSERT INTO test_answer (attempt_id, question_id, chosen_option, is_correct)
                VALUES (?, ?, ?, ?)
                ON CONFLICT (attempt_id, question_id)
                DO UPDATE SET chosen_option = EXCLUDED.chosen_option,
                              is_correct = EXCLUDED.is_correct
                """;
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, attemptId);
            statement.setLong(2, questionId);
            if (chosenOption == null) {
                statement.setNull(3, Types.INTEGER);
            } else {
                statement.setInt(3, chosenOption);
            }
            statement.setBoolean(4, isCorrect);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось сохранить ответ на вопрос", e);
        }
    }

    @Override
    public void completeAttempt(long attemptId, int correct, int total, int testLevel) {
        String sql = """
                UPDATE test_attempt
                SET finished_at = NOW(),
                    correct = ?,
                    total = ?,
                    test_level = ?,
                    status = 'completed'
                WHERE id = ?
                """;
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, correct);
            statement.setInt(2, total);
            statement.setInt(3, testLevel);
            statement.setLong(4, attemptId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось завершить попытку теста", e);
        }
    }

    @Override
    public void abandonAttempt(long attemptId) {
        String sql = """
                UPDATE test_attempt
                SET finished_at = NOW(),
                    status = 'abandoned'
                WHERE id = ?
                """;
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, attemptId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось отметить отмену теста", e);
        }
    }

    @Override
    public Optional<Integer> findLastTestLevel(long userId, long skillId) {
        String sql = """
                SELECT test_level
                FROM test_attempt
                WHERE user_id = ? AND skill_id = ? AND status = 'completed' AND test_level IS NOT NULL
                ORDER BY finished_at DESC, id DESC
                LIMIT 1
                """;
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, skillId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(rs.getInt("test_level")) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось загрузить результат прошлого теста", e);
        }
    }

    private TestQuestion readQuestion(ResultSet rs) throws SQLException {
        return new TestQuestion(
                rs.getLong("id"),
                rs.getLong("skill_id"),
                rs.getInt("level"),
                rs.getString("question"),
                readOptions(rs.getString("options")),
                rs.getInt("correct_index"),
                rs.getString("explanation"),
                rs.getString("topic"),
                rs.getString("source")
        );
    }

    private String writeOptions(List<String> options) {
        try {
            return objectMapper.writeValueAsString(options);
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось сериализовать варианты ответа", e);
        }
    }

    private List<String> readOptions(String json) {
        try {
            return objectMapper.readValue(json, STRING_LIST);
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось прочитать варианты ответа", e);
        }
    }
}
