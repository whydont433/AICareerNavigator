package navigator.testing;

import navigator.Command;
import navigator.trajectory.api.RoleProfile;
import navigator.trajectory.api.RoleProfileApi;
import navigator.trajectory.api.RoleProfileSkill;
import navigator.trajectory.api.SkillProfileApi;
import navigator.trajectory.api.UserSkill;
import navigator.trajectory.api.UserTarget;
import navigator.trajectory.external.RoleCatalog;
import navigator.trajectory.external.RoleInfo;
import navigator.trajectory.external.SkillDictionary;
import navigator.user.User;
import navigator.user.UserService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Scanner;

public class TestController {

    private final UserService users;
    private final RoleProfileApi roleProfiles;
    private final SkillProfileApi skillProfiles;
    private final RoleCatalog roles;
    private final SkillDictionary dictionary;
    private final TestService testService;
    private final TestConsoleView view;
    private final Scanner scanner;

    public TestController(
            UserService users,
            RoleProfileApi roleProfiles,
            SkillProfileApi skillProfiles,
            RoleCatalog roles,
            SkillDictionary dictionary,
            TestService testService,
            Scanner scanner
    ) {
        this.users = users;
        this.roleProfiles = roleProfiles;
        this.skillProfiles = skillProfiles;
        this.roles = roles;
        this.dictionary = dictionary;
        this.testService = testService;
        this.view = new TestConsoleView();
        this.scanner = scanner;
    }

    public Map<String, Command> commands() {
        return Map.of(
                "test", this::test,
                "boss", this::boss
        );
    }

    private void test(String[] args) {
        User user = users.requireUser();
        UserTarget target = skillProfiles.getTarget(user.id())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Сначала выберите профессию: select vacancy"));

        Optional<RoleProfile> profileOpt = roleProfiles.find(target.roleId(), target.grade());

        if (args.length == 0) {
            if (profileOpt.isEmpty()) {
                System.out.println("Нет данных по этой роли и грейду.");
                return;
            }
            printRoleSkillsForTest(user.id(), profileOpt.get());
            return;
        }

        String query = String.join(" ", args).trim();
        List<Long> found = dictionary.find(query);
        if (found.isEmpty()) {
            throw new IllegalArgumentException("Навык «" + query + "» не найден.");
        }
        if (found.size() > 1) {
            List<String> names = found.stream().map(dictionary::nameOf).toList();
            throw new IllegalArgumentException(
                    "«" + query + "» — это несколько навыков: " + String.join(", ", names));
        }

        long skillId = found.get(0);
        Integer requiredLevel = profileOpt.flatMap(p -> p.skills().stream()
                .filter(s -> s.skillId() == skillId)
                .map(RoleProfileSkill::requiredLevel)
                .findFirst()).orElse(null);

        Integer userLevel = skillProfiles.getSkills(user.id()).stream()
                .filter(s -> s.skillId() == skillId)
                .map(UserSkill::level)
                .findFirst()
                .orElse(null);

        int targetLevel = TestScoring.resolveTargetLevel(requiredLevel, userLevel);
        runSingleTest(user, target, skillId, targetLevel, requiredLevel);
    }

    private void boss(String[] args) {
        if (args.length != 0) {
            throw new IllegalArgumentException("Использование: boss");
        }
        User user = users.requireUser();
        UserTarget target = skillProfiles.getTarget(user.id())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Сначала выберите профессию: select vacancy"));

        RoleProfile profile = roleProfiles.find(target.roleId(), target.grade())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Нет данных по этой роли и грейду. Испытание «Карьерный босс» недоступно."));

        List<RoleProfileSkill> topSkills = profile.skills().stream()
                .sorted(Comparator.comparingDouble(RoleProfileSkill::weight).reversed()
                        .thenComparingLong(RoleProfileSkill::skillId))
                .limit(TestService.BOSS_SKILLS)
                .toList();

        if (topSkills.isEmpty()) {
            System.out.println("В профиле роли нет навыков для испытания.");
            return;
        }

        System.out.printf("===== Испытание «Карьерный босс»: %s (%s) =====%n",
                roleName(target.roleId()), target.grade());
        System.out.println("Навыков к проверке: " + topSkills.size());

        List<String> failedSkills = new ArrayList<>();
        for (int i = 0; i < topSkills.size(); i++) {
            RoleProfileSkill skill = topSkills.get(i);
            System.out.printf("%n--- Этап %d из %d: %s (нужен уровень %d/6) ---%n",
                    i + 1, topSkills.size(), dictionary.nameOf(skill.skillId()), skill.requiredLevel());

            Optional<TestRunResult> resOpt = runSingleTest(
                    user, target, skill.skillId(), skill.requiredLevel(), skill.requiredLevel()
            );

            if (resOpt.isEmpty()) {
                System.out.println("Испытание «Карьерный босс» прервано.");
                return;
            }

            TestRunResult res = resOpt.get();
            if (res.testLevel() < skill.requiredLevel()) {
                failedSkills.add(res.skillName() + " (" + res.testLevel() + "/" + skill.requiredLevel() + ")");
            }
        }

        if (failedSkills.isEmpty()) {
            view.printBossOutcome(true, "Все ключевые навыки подтверждены на требуемом уровне.");
        } else {
            view.printBossOutcome(false, "Нужно подтянуть: " + String.join(", ", failedSkills));
        }
    }

    private Optional<TestRunResult> runSingleTest(
            User user,
            UserTarget target,
            long skillId,
            int targetLevel,
            Integer requiredLevel
    ) {
        String skillName = dictionary.nameOf(skillId);
        System.out.println("Подготовка теста по навыку «" + skillName + "»...");

        Optional<TestService.PreparedTest> preparedOpt;
        try {
            preparedOpt = testService.prepareTest(
                    user.id(), skillId, skillName, roleName(target.roleId()), target.grade(), targetLevel
            );
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("Подготовка теста прервана.");
            return Optional.empty();
        }

        if (preparedOpt.isEmpty()) {
            System.out.println("Не удалось подготовить тест по навыку, попробуйте позже");
            return Optional.empty();
        }

        TestService.PreparedTest prepared = preparedOpt.get();
        System.out.printf("Тест: %s (уровни %d–%d, всего %d вопросов). Ответ: 1–4, s — пропустить, q — выйти.%n",
                prepared.skillName(), prepared.levelFrom(), prepared.levelTo(), prepared.questions().size());

        List<TestService.UserAnswer> answers = new ArrayList<>(prepared.questions().size());
        for (int i = 0; i < prepared.questions().size(); i++) {
            TestQuestion q = prepared.questions().get(i);
            System.out.printf("%nВопрос %d/%d [Уровень %d]: %s%n",
                    i + 1, prepared.questions().size(), q.level(), q.question());
            for (int opt = 0; opt < q.options().size(); opt++) {
                System.out.printf("  %d) %s%n", opt + 1, q.options().get(opt));
            }

            while (true) {
                System.out.print("Ваш ответ (1–4, s — пропуск, q — выход): ");
                if (!scanner.hasNextLine()) {
                    testService.abandonAttempt(prepared.attemptId());
                    return Optional.empty();
                }
                String input = scanner.nextLine().trim();
                if (input.equalsIgnoreCase("q")) {
                    testService.abandonAttempt(prepared.attemptId());
                    System.out.println("Тест прерван. Результат не сохранён.");
                    return Optional.empty();
                }
                if (input.equalsIgnoreCase("s")) {
                    testService.saveAnswer(prepared.attemptId(), q.id(), null, false);
                    answers.add(new TestService.UserAnswer(q, null, false));
                    break;
                }
                if (input.equals("1") || input.equals("2") || input.equals("3") || input.equals("4")) {
                    int chosen = Integer.parseInt(input) - 1;
                    boolean correct = chosen == q.correctIndex();
                    testService.saveAnswer(prepared.attemptId(), q.id(), chosen, correct);
                    answers.add(new TestService.UserAnswer(q, chosen, correct));
                    break;
                }
                System.out.println("Введите 1, 2, 3, 4, s (пропуск) или q (выход).");
            }
        }

        TestRunResult result = testService.completeAttempt(user.id(), prepared, requiredLevel, answers);
        view.printResult(result);
        testService.publishCompleted(result);
        return Optional.of(result);
    }

    private void printRoleSkillsForTest(long userId, RoleProfile profile) {
        Map<Long, UserSkill> userSkills = new HashMap<>();
        for (UserSkill us : skillProfiles.getSkills(userId)) {
            userSkills.put(us.skillId(), us);
        }

        System.out.printf("Навыки роли %s (%s) для тестирования:%n",
                roleName(profile.roleId()), profile.grade());
        for (RoleProfileSkill rs : profile.skills()) {
            UserSkill us = userSkills.get(rs.skillId());
            Integer lastTest = us != null && us.tested()
                    ? us.testLevel()
                    : testService.findLastTestLevel(userId, rs.skillId()).orElse(null);

            String lastInfo = lastTest != null ? "последний тест: " + lastTest + "/6" : "тест не пройден";
            System.out.printf("  %s — нужен уровень %d/6 (в %.0f%% вакансий), %s%n",
                    dictionary.nameOf(rs.skillId()), rs.requiredLevel(), rs.weight() * 100, lastInfo);
        }
        System.out.println("\nЗапуск теста: test <навык>   |   Испытание по топ-3 навыкам: boss");
    }

    private String roleName(String roleId) {
        for (RoleInfo role : roles.all()) {
            if (role.id().equals(roleId)) {
                return role.name();
            }
        }
        return roleId;
    }
}
