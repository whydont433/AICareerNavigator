package navigator.user;

public class UserService {
    private final UserRepository repository;
    private User currentUser;

    public UserService(UserRepository repository) {
        this.repository = repository;
    }

    public User register(String rawName, char[] password) {
        String name = validate(rawName);
        String passwordHash = PasswordHasher.hash(password);
        currentUser = repository.create(name, passwordHash)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Имя \"" + name + "\" уже занято. Войти: login " + name));
        return currentUser;
    }

    public User login(String rawName, char[] password) {
        String name = validate(rawName);
        currentUser = repository.findForLogin(name)
                .filter(account -> PasswordHasher.matches(password, account.passwordHash()))
                .map(UserRepository.LoginData::user)
                .orElseThrow(() -> new IllegalArgumentException("Неверное имя или пароль"));
        return currentUser;
    }

    public void logout() {
        if (currentUser == null) {
            throw new IllegalArgumentException("Вы не вошли");
        }
        currentUser = null;
    }

    public boolean isLoggedIn() {
        return currentUser != null;
    }

    public User requireUser() {
        if (currentUser == null) {
            throw new IllegalArgumentException("Сначала войдите: login <имя>");
        }
        return currentUser;
    }

    private String validate(String rawName) {
        String name = rawName == null ? "" : rawName.trim();
        if (!name.matches("[\\p{L}\\p{N}_-]{2,32}")) {
            throw new IllegalArgumentException("Имя: 2–32 символа, буквы, цифры, _ или -, без пробелов");
        }
        return name;
    }
}
