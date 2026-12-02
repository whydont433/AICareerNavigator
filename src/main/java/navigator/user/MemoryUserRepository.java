package navigator.user;

import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public class MemoryUserRepository implements UserRepository {
    private final Map<String, LoginData> users = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private long nextId = 1;

    @Override
    public synchronized Optional<LoginData> findForLogin(String name) {
        return Optional.ofNullable(users.get(name));
    }

    @Override
    public synchronized Optional<User> create(String name, String passwordHash) {
        if (users.containsKey(name)) {
            return Optional.empty();
        }
        User user = new User(nextId++, name);
        users.put(name, new LoginData(user, passwordHash));
        return Optional.of(user);
    }
}
