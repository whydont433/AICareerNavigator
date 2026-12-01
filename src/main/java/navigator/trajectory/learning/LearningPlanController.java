package navigator.trajectory.learning;

import navigator.Command;
import navigator.trajectory.api.UserTarget;
import navigator.trajectory.external.RoleCatalog;
import navigator.trajectory.external.RoleInfo;
import navigator.trajectory.profile.SkillProfileService;
import navigator.user.UserService;

import java.util.Map;
import java.util.Scanner;

public class LearningPlanController {
    private final UserService users;
    private final SkillProfileService profiles;
    private final LearningPlanService plans;
    private final Scanner scanner;
    private final RoleCatalog roleCatalog;

    public LearningPlanController(UserService users, SkillProfileService profiles,
                                  LearningPlanService plans, Scanner scanner, RoleCatalog roleCatalog) {
        this.users = users; this.profiles = profiles; this.plans = plans; this.scanner = scanner;
        this.roleCatalog = roleCatalog;
    }

    public Map<String, Command> commands() {
        return Map.of("my trajectory", this::show);
    }

    public void configureAndGenerate() {
        long userId = users.requireUser().id();
        UserTarget target = profiles.getTarget(userId)
                .orElseThrow(() -> new IllegalArgumentException("Сначала выберите профессию."));
        System.out.println("""

                Сколько времени вы готовы уделять обучению?
                Выберите удобное расписание (план будет подстроен под длительность занятия):
                """);
        for (int i = 0; i < LearningScheduleOption.OPTIONS.length; i++) {
            System.out.printf("%2d — %s%n", i + 1, LearningScheduleOption.OPTIONS[i].title());
        }
        System.out.println(" 0 — пока не создавать план");
        System.out.print("Ваш выбор: ");
        if (!scanner.hasNextLine()) return;
        String answer = scanner.nextLine().trim();
        if (answer.equals("0")) {
            System.out.println("План можно создать позже командой my trajectory setup.");
            return;
        }
        int number;
        try { number = Integer.parseInt(answer); }
        catch (NumberFormatException e) { System.out.println("Не удалось распознать выбор. План пока не создан."); return; }
        LearningScheduleOption schedule = LearningScheduleOption.byNumber(number);
        create(userId, target, schedule);
    }

    private void create(long userId, UserTarget target, LearningScheduleOption schedule) {
        String roleName = roleCatalog.all().stream()
                .filter(role -> role.id().equals(target.roleId()))
                .map(RoleInfo::name)
                .findFirst()
                .orElse(target.roleId());

        System.out.printf(
                "%nФормирую учебный план для %s (%s), расписание: %s...%n",
                roleName,
                target.grade(),
                schedule.title()
        );
        try {
            plans.generate(userId, target, schedule);
            System.out.println("План сохранён. Просмотр: my trajectory");
            plans.print(userId, false);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("Создание плана прервано.");
        } catch (Exception e) {
            System.out.println("Не удалось создать учебный план: " + e.getMessage());
            System.out.println("Профессия и профиль навыков сохранены. Попробуйте позже: my trajectory setup");
        }
    }

    private void show(String[] args) {
        long userId = users.requireUser().id();
        if (args.length == 0) {
            plans.print(userId, false);
            return;
        }
        switch (args[0].toLowerCase()) {
            case "full" -> {
                if (args.length != 1) throw new IllegalArgumentException("Использование: my trajectory full");
                plans.print(userId, true);
            }
            case "setup", "rebuild" -> {
                if (args.length != 1) throw new IllegalArgumentException("Использование: my trajectory setup");
                UserTarget target = profiles.getTarget(userId)
                        .orElseThrow(() -> new IllegalArgumentException("Сначала выберите профессию: select vacancy"));
                configureAndGenerate();
            }
            default -> throw new IllegalArgumentException("Использование: my trajectory [full|setup]");
        }
    }
}
