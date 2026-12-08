package navigator.trajectory.external;


import navigator.common.Grade;
import navigator.config.DatabaseConfig;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

//Ищет в базе ссылки на реальные вакансии, где встречается навык.
public class VacancyLinkFinder {

    public record VacancyLink(String title, String employer, String url) {
    }


    public List<VacancyLink> find(String roleId, Grade grade, long skillId, int limit) {

        String sql = """
                SELECT v.name, v.employer, v.url
                FROM vacancy_skills vs
                JOIN vacancies v ON v.id = vs.vacancy_id
                WHERE vs.skill_id = ?
                  AND v.profession_id::text = ?
                  AND v.grade = ?
                  AND v.url IS NOT NULL
                  AND v.url <> ''
                ORDER BY (vs.need = 'required') DESC,
                         v.published_at DESC NULLS LAST,
                         v.id DESC
                LIMIT ?
                """;

        List<VacancyLink> links = new ArrayList<>();

        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, skillId);
            statement.setString(2, roleId);
            statement.setString(3, grade.name());
            statement.setInt(4, limit);

            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    String employer = rows.getString("employer");
                    links.add(new VacancyLink(
                            rows.getString("name"),
                            employer == null ? "" : employer.trim(),
                            rows.getString("url")
                    ));
                }
            }

        } catch (SQLException e) {
            return List.of();
        }

        return links;
    }
}
