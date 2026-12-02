package navigator;

import navigator.analysis.PostgresVacancyAnalysisRepository;
import navigator.analysis.VacancyAnalysisRepository;
import navigator.analysis.VacancyAnalysisService;
import navigator.config.DatabaseConfig;
import navigator.flow.CareerFlowController;
import navigator.gigachat.GigaChatClient;
import navigator.skills.PostgresSkillRepository;
import navigator.skills.SkillExtractionService;
import navigator.skills.SkillNormalizationService;
import navigator.skills.SkillRepository;
import navigator.skills.SkillSynonymDictionary;
import navigator.skills.SkillSynonymService;
import navigator.testing.AiTestQuestionGenerator;
import navigator.testing.PostgresTestRepository;
import navigator.testing.QuestionBankLoader;
import navigator.testing.TestController;
import navigator.testing.TestRepository;
import navigator.testing.TestService;
import navigator.trajectory.TrajectoryController;
import navigator.trajectory.alternative.AlternativeCareerService;
import navigator.trajectory.api.SkillSource;
import navigator.trajectory.external.PostgresRoleCatalog;
import navigator.trajectory.external.PostgresSkillDictionary;
import navigator.trajectory.external.PostgresVacancyReader;
import navigator.trajectory.external.RoleCatalog;
import navigator.trajectory.external.SkillDictionary;
import navigator.trajectory.external.VacancyReader;
import navigator.trajectory.learning.LearningPlanController;
import navigator.trajectory.learning.LearningPlanRepository;
import navigator.trajectory.learning.LearningPlanService;
import navigator.trajectory.learning.PostgresLearningPlanRepository;
import navigator.trajectory.matching.MatchingService;
import navigator.trajectory.profile.PostgresUserSkillRepository;
import navigator.trajectory.profile.PostgresUserTargetRepository;
import navigator.trajectory.profile.SkillProfileService;
import navigator.trajectory.profile.UserSkillRepository;
import navigator.trajectory.profile.UserTargetRepository;
import navigator.trajectory.role.PostgresRoleProfileRepository;
import navigator.trajectory.role.RoleProfileRepository;
import navigator.trajectory.role.RoleProfileService;
import navigator.user.DbUserRepository;
import navigator.user.UserController;
import navigator.user.UserService;
import navigator.vacancy.PostgresVacancyRepository;
import navigator.vacancy.VacancyController;
import navigator.vacancy.VacancyRepository;
import navigator.vacancy.VacancyService;
import navigator.vacancy.VacancyRepository;
import navigator.vacancy.VacancyService;

import java.io.Console;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Scanner;
import java.util.TreeMap;

public class Main {

    public static void main(String[] args) {

        Console console = System.console();
        Scanner in = console == null ? new Scanner(System.in) : new Scanner(console.reader());

        DatabaseConfig databaseConfig = new DatabaseConfig();

        try {
            DatabaseConfig.ensureSchema();
        } catch (SQLException e) {
            System.err.println("База данных недоступна: " + e.getMessage());
            System.err.println("Проверьте, что PostgreSQL запущен (docker compose up -d), "
                    + "а DB_URL / DB_USER / DB_PASSWORD заданы верно.");
            return;
        }

        UserService userService = new UserService(
                new DbUserRepository(
                        DatabaseConfig.url(),
                        DatabaseConfig.user(),
                        DatabaseConfig.password()
                )
        );

        VacancyRepository vacancyRepository = new PostgresVacancyRepository(databaseConfig);
        VacancyService vacancyService = new VacancyService(vacancyRepository);

        GigaChatClient gigaChatClient = new GigaChatClient();
        SkillExtractionService extractionService = new SkillExtractionService(gigaChatClient);
        SkillSynonymDictionary synonymDictionary = new SkillSynonymDictionary();
        SkillNormalizationService normalizationService = new SkillNormalizationService(synonymDictionary);
        SkillSynonymService synonymService = new SkillSynonymService(gigaChatClient, synonymDictionary);

        try {
            synonymService.loadKnownSynonyms();
        } catch (SQLException e) {
            System.err.println("Не удалось загрузить словарь синонимов: " + e.getMessage());
        }

        SkillRepository skillRepository = new PostgresSkillRepository();
        VacancyAnalysisRepository analysisRepository = new PostgresVacancyAnalysisRepository(skillRepository);
        VacancyAnalysisService vacancyAnalysisService =
                new VacancyAnalysisService(analysisRepository, extractionService, normalizationService);

        VacancyController vacancyController =
                new VacancyController(vacancyService, vacancyRepository, vacancyAnalysisService, in);

        UserController userController = new UserController(userService, console, in);

        RoleCatalog roleCatalog = new PostgresRoleCatalog();
        SkillDictionary skillDictionary = new PostgresSkillDictionary(synonymDictionary);
        RoleProfileRepository roleProfileRepository = new PostgresRoleProfileRepository();
        UserSkillRepository userSkillRepository = new PostgresUserSkillRepository();
        UserTargetRepository userTargetRepository = new PostgresUserTargetRepository();
        VacancyReader trajectoryVacancies = new PostgresVacancyReader();


        AlternativeCareerService alternativeCareerService = new AlternativeCareerService(
                userSkillRepository, roleProfileRepository, userTargetRepository, roleCatalog
        );

        RoleProfileService roleProfileService = new RoleProfileService(roleProfileRepository, trajectoryVacancies, roleCatalog);

        SkillProfileService skillProfileService = new SkillProfileService(
                userSkillRepository, userTargetRepository, roleCatalog, skillDictionary
        );

        MatchingService matchingService = new MatchingService(roleProfileRepository, userSkillRepository);

        LearningPlanRepository learningPlanRepository = new PostgresLearningPlanRepository();
        LearningPlanService learningPlanService = new LearningPlanService(roleProfileService, skillProfileService, skillDictionary,
                        roleCatalog, gigaChatClient, learningPlanRepository);

        TrajectoryController trajectoryController = new TrajectoryController(
                userService, roleCatalog, roleProfileService,
                skillProfileService, matchingService, skillDictionary, in
        );


        // Модуль 4.5: Контрольные испытания («Карьерный босс»)
        TestRepository testRepository = new PostgresTestRepository();
        QuestionBankLoader questionBankLoader = new QuestionBankLoader();
        AiTestQuestionGenerator questionGenerator = new AiTestQuestionGenerator(gigaChatClient);
        TestService testService = new TestService(testRepository, questionGenerator, questionBankLoader);

        // Обработка события TestCompleted модулем 4.2
        testService.onTestCompleted(event -> {
            Optional<Integer> previous = skillProfileService.recordTest(
                    event.userId(), event.skillId(), event.testLevel()
            );
            if (previous.isPresent()) {
                System.out.printf("Вы указали %d, по тесту %d — изменить? (y/n): ",
                        previous.get(), event.testLevel());
                if (in.hasNextLine()) {
                    String answer = in.nextLine().trim().toLowerCase(Locale.ROOT);
                    if (answer.equals("y") || answer.equals("yes")
                            || answer.equals("д") || answer.equals("да")) {
                        skillProfileService.setLevel(
                                event.userId(), event.skillId(), event.testLevel(), SkillSource.TEST
                        );
                        System.out.printf("Уровень навыка «%s» обновлён до %d/6.%n",
                                skillDictionary.nameOf(event.skillId()), event.testLevel());
                    }
                }
            }
        });

        TestController testController = new TestController(
                userService, roleProfileService, skillProfileService,
                roleCatalog, skillDictionary, testService, in
        );
        LearningPlanController learningPlanController = new LearningPlanController(
                        userService, skillProfileService, learningPlanService, in, roleCatalog);
        LearningPlanService plans = new LearningPlanService(
                roleProfileService,
                skillProfileService,
                skillDictionary,
                roleCatalog,
                gigaChatClient,
                learningPlanRepository
        );
        CareerFlowController flowController = new CareerFlowController(
                        userService, plans, vacancyService, vacancyAnalysisService,
                synonymService, roleCatalog, roleProfileService,
                skillProfileService, trajectoryController, alternativeCareerService, in
                );

        Map<String, Command> commands = new TreeMap<>();

        addCommands(commands, userController.commands());
        addCommands(commands, flowController.commands());
        addCommands(commands, testController.commands());
        addCommands(commands, learningPlanController.commands());

        System.out.println("""
                AI Career Navigator.
                Команды:
                  register <имя>      — регистрация, затем ввод пароля
                  login <имя>         — вход, затем ввод пароля
                  select vacancy      — выбрать профессию и оценить свои навыки
                  change my vacancy   — сменить выбранную профессию
                  report              — отчёт: профессия, навыки, соответствие, альтернативы
                  my trajectory       — посмотреть первые 5 дней обучения
                  my trajectory full  — посмотреть весь план обучения
                  my trajectory setup — изменить график обучения и создать новый план
                  test [навык]        — пройти контрольный тест по навыку
                  boss                — испытание «Карьерный босс» по топ-3 навыкам роли
                  whoami, logout, exit
                """);

        while (true) {

            System.out.print("> ");

            if (!in.hasNextLine()) {
                break;
            }

            String line = in.nextLine().trim();

            if (line.isEmpty()) {
                continue;
            }

            if (line.equals("exit")) {
                break;
            }

            String[] parts = line.split("\\s+");

            Command command = null;
            int commandWords = 0;

            for (int n = Math.min(3, parts.length); n >= 1; n--) {
                String key = String.join(" ", Arrays.copyOfRange(parts, 0, n))
                        .toLowerCase();

                command = commands.get(key);

                if (command != null) {
                    commandWords = n;
                    break;
                }
            }

            if (command == null) {
                System.out.println("Неизвестная команда. Доступные: " + commands.keySet() + ", exit");
                continue;
            }

            try {
                command.execute(Arrays.copyOfRange(parts, commandWords, parts.length));

            } catch (IllegalArgumentException e) {
                System.out.println(e.getMessage());

            } catch (Exception e) {
                System.err.println(describe(e));

                if (System.getenv("DEBUG") != null) {
                    e.printStackTrace();
                }
            }
        }

        System.out.println("Приложение завершено.");
    }

    private static String describe(Throwable error) {

        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof SQLException sql) {
                String state = sql.getSQLState();

                if (state == null || state.startsWith("08")) {
                    return "База данных недоступна: " + sql.getMessage();
                }

                return "Ошибка базы данных: " + sql.getMessage();
            }
        }

        String message = error.getMessage();

        return "Ошибка: " + (message == null ? error.getClass().getSimpleName() : message);
    }

    private static void addCommands(
            Map<String, Command> all,
            Map<String, Command> fromModule
    ) {

        for (String name : fromModule.keySet()) {

            if (all.containsKey(name)) {
                throw new IllegalStateException(
                        "Команда «" + name
                                + "» уже занята другим модулем"
                );
            }

            all.put(name, fromModule.get(name));
        }
    }
}
