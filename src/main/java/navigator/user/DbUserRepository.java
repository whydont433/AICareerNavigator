package navigator.user;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public class DbUserRepository implements UserRepository {
    private final String dbUrl;
    private final String user;
    private final String password;

    public DbUserRepository(String dbUrl, String user, String password) {
        this.dbUrl = dbUrl;
        this.user = user;
        this.password = password;
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(dbUrl, user, password);
    }

    @Override
    public Optional<LoginData> findForLogin(String name) {
        String sql = "SELECT id, name, password_hash FROM app_users WHERE name = ?";
        try (Connection connection = getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, name.toLowerCase());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    User account = new User(rs.getLong("id"), rs.getString("name"));
                    return Optional.of(new LoginData(account, rs.getString("password_hash")));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Не удалось получить пользователя", e);
        }
    }

    @Override
    public Optional<User> create(String name, String passwordHash) {
        String sql = """
                INSERT INTO app_users (name, password_hash)
                VALUES (?, ?)
                ON CONFLICT (name) DO NOTHING
                RETURNING id, name
                """;
        try (Connection connection = getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, name.toLowerCase());
            stmt.setString(2, passwordHash);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new User(rs.getLong("id"), rs.getString("name")));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Ошибка при создании пользователя", e);
        }
    }
}
