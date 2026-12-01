package navigator.user;

import java.util.Optional;

public interface UserRepository {
    Optional<LoginData> findForLogin(String name);

    Optional<User> create(String name, String passwordHash);

    record LoginData(User user, String passwordHash) {}
}
