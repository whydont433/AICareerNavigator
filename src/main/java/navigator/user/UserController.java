package navigator.user;

import navigator.Command;
import java.io.Console;
import java.util.Arrays;
import java.util.Map;
import java.util.Scanner;

public class UserController {
    private final UserService service;
    private final Console console;
    private final Scanner in;

    public UserController(UserService service, Console console, Scanner in) {
        this.service = service;
        this.console = console;
        this.in = in;
    }

    public Map<String, Command> commands() {
        return Map.of(
                "register", this::register,
                "login", this::login,
                "logout", this::logout,
                "whoami", this::whoami
        );
    }

    private void register(String[] args) {
        String name = oneArg(args, "register <имя>");
        char[] password = readPassword();
        try {
            User u = service.register(name, password);
            System.out.println("Готово, " + u.name() + "! Вы вошли.");
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private void login(String[] args) {
        String name = oneArg(args, "login <имя>");
        char[] password = readPassword();
        try {
            User u = service.login(name, password);
            System.out.println("Привет, " + u.name() + "!");
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private char[] readPassword() {
        if (console != null) {
            char[] password = console.readPassword("Пароль: ");
            if (password != null) {
                return password;
            }
        } else {
            System.out.print("Пароль: ");
            System.out.flush();
            if (in.hasNextLine()) {
                return in.nextLine().toCharArray();
            }
        }
        throw new IllegalArgumentException("Ввод пароля прерван");
    }

    private void logout(String[] args) {
        service.logout();
        System.out.println("Вы вышли.");
    }

    private void whoami(String[] args) {
        System.out.println(service.isLoggedIn() ? "Вы: " + service.requireUser().name() : "Вы не вошли.");
    }

    private String oneArg(String[] args, String usage) {
        if (args.length != 1) {
            throw new IllegalArgumentException("Использование: " + usage);
        }
        return args[0];
    }
}
