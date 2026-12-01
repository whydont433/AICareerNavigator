package navigator.trajectory.learning;

import navigator.config.DatabaseConfig;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public class PostgresLearningPlanRepository implements LearningPlanRepository {
    @Override
    public void save(long userId, String roleId, String grade, LearningScheduleOption schedule, String planJson) {
        String sql = """
            INSERT INTO learning_plans(user_id, role_id, grade, schedule_id, schedule_title,
                sessions_per_week, minutes_per_session, plan_json, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?::jsonb, NOW())
            ON CONFLICT (user_id) DO UPDATE SET role_id=EXCLUDED.role_id, grade=EXCLUDED.grade,
                schedule_id=EXCLUDED.schedule_id, schedule_title=EXCLUDED.schedule_title,
                sessions_per_week=EXCLUDED.sessions_per_week,
                minutes_per_session=EXCLUDED.minutes_per_session,
                plan_json=EXCLUDED.plan_json, updated_at=NOW()
            """;
        try (Connection c = DatabaseConfig.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId); ps.setString(2, roleId); ps.setString(3, grade);
            ps.setString(4, schedule.id()); ps.setString(5, schedule.title());
            ps.setInt(6, schedule.sessionsPerWeek()); ps.setInt(7, schedule.minutesPerSession());
            ps.setString(8, planJson); ps.executeUpdate();
        } catch (SQLException e) { throw new IllegalStateException("Не удалось сохранить учебный план", e); }
    }

    @Override
    public Optional<SavedLearningPlan> find(long userId) {
        String sql = """
            SELECT role_id, grade, schedule_id, schedule_title, sessions_per_week,
                   minutes_per_session, plan_json::text
            FROM learning_plans WHERE user_id=?
            """;
        try (Connection c = DatabaseConfig.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                LearningScheduleOption option = new LearningScheduleOption(
                    rs.getString("schedule_id"), rs.getString("schedule_title"),
                    rs.getInt("sessions_per_week"), rs.getInt("minutes_per_session"));
                return Optional.of(new SavedLearningPlan(rs.getString("role_id"), rs.getString("grade"),
                    option, rs.getString("plan_json")));
            }
        } catch (SQLException e) { throw new IllegalStateException("Не удалось загрузить учебный план", e); }
    }
}
