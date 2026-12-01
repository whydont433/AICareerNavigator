
package navigator.trajectory.learning;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import navigator.gigachat.GigaChatClient;
import navigator.gigachat.PromptLoader;
import navigator.trajectory.api.RoleProfile;
import navigator.trajectory.api.RoleProfileSkill;
import navigator.trajectory.api.UserSkill;
import navigator.trajectory.api.UserTarget;
import navigator.trajectory.external.RoleCatalog;
import navigator.trajectory.external.RoleInfo;
import navigator.trajectory.external.SkillDictionary;
import navigator.trajectory.profile.SkillProfileService;
import navigator.trajectory.role.RoleProfileService;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class LearningPlanService {

    private static final int BATCH_SIZE = 5;
    private static final int TOTAL_BATCHES = 6;
    private static final int TOTAL_SESSIONS =
            BATCH_SIZE * TOTAL_BATCHES;

    private static final int MAX_ATTEMPTS = 3;

    private static final int CONNECT_TIMEOUT = 4000;
    private static final int READ_TIMEOUT = 4000;

    private final RoleProfileService roles;
    private final SkillProfileService profiles;
    private final SkillDictionary dictionary;
    private final RoleCatalog roleCatalog;
    private final GigaChatClient gigaChat;
    private final LearningPlanRepository repository;

    private final ObjectMapper mapper = new ObjectMapper();

    // Кэш результатов проверки ссылок.
    private final Map<String, Boolean> urlCache =
            new ConcurrentHashMap<>();

    public LearningPlanService(
            RoleProfileService roles,
            SkillProfileService profiles,
            SkillDictionary dictionary,
            RoleCatalog roleCatalog,
            GigaChatClient gigaChat,
            LearningPlanRepository repository
    ) {
        this.roles = roles;
        this.profiles = profiles;
        this.dictionary = dictionary;
        this.roleCatalog = roleCatalog;
        this.gigaChat = gigaChat;
        this.repository = repository;
    }

    //Генерирует 30 занятий шестью блоками по 5 занятий.
    public void generate(
            long userId,
            UserTarget target,
            LearningScheduleOption schedule
    ) throws IOException, InterruptedException {

        showProgress(
                "Подготавливаем учебную траекторию..."
        );

        RoleProfile role = roles.find(
                target.roleId(),
                target.grade()
        ).orElseThrow(() -> new IllegalArgumentException(
                "Нет профиля выбранной профессии. "
                        + "Сначала выполните select vacancy."
        ));

        Map<Long, UserSkill> actual = new HashMap<>();

        for (UserSkill skill : profiles.getSkills(userId)) {
            actual.put(skill.skillId(), skill);
        }

        // Определяем навыки, которые нужно развивать.
        List<RoleProfileSkill> gaps = new ArrayList<>();

        for (RoleProfileSkill required : role.skills()) {

            UserSkill current = actual.get(required.skillId());

            int currentLevel = current == null
                    ? 0
                    : current.level();

            if (currentLevel < required.requiredLevel()) {
                gaps.add(required);
            }
        }

        // Сортируем по востребованности и разнице уровней.
        gaps.sort(
                Comparator.comparingDouble(
                                (RoleProfileSkill skill) -> {

                                    UserSkill current =
                                            actual.get(skill.skillId());

                                    int level = current == null
                                            ? 0
                                            : current.level();

                                    return skill.weight()
                                            * (skill.requiredLevel() - level);
                                }
                        ).reversed()
                        .thenComparing(
                                Comparator.comparingDouble(
                                        RoleProfileSkill::weight
                                ).reversed()
                        )
        );

        if (gaps.isEmpty()) {
            throw new IllegalArgumentException(
                    "Все навыки выбранной профессии уже соответствуют "
                            + "целевому уровню. План обучения не требуется."
            );
        }

        String professionName = roleCatalog.all().stream()
                .filter(r -> r.id().equals(target.roleId()))
                .map(RoleInfo::name)
                .findFirst()
                .orElse(target.roleId());

        String system = PromptLoader.load(
                "learning_trajectory.txt"
        );

        showProgress(
                "Анализируем пробелы в навыках и распределяем учебную нагрузку..."
        );

        // Java самостоятельно выбирает навыки для 30 занятий.
        List<RoleProfileSkill> selectedSkills =
                selectSkillsForPlan(gaps);

        // Java самостоятельно назначает навык каждому дню.
        List<Long> dailyAssignments =
                distributeSkills(selectedSkills, actual);

        ArrayNode allSessions = mapper.createArrayNode();

        int totalDurationMinutes = 0;

        ObjectNode finalRoot = mapper.createObjectNode();

        Map<Long, Integer> priorityOrder = new HashMap<>();

        for (int i = 0; i < gaps.size(); i++) {
            priorityOrder.put(gaps.get(i).skillId(), i);
        }

        showProgress(
                "Распределение навыков завершено. " + "Начинаем формировать 30 учебных занятий."
        );

        for (int batch = 1; batch <= TOTAL_BATCHES; batch++) {

            int startDay = (batch - 1) * BATCH_SIZE + 1;
            int endDay = batch * BATCH_SIZE;

            showProgress(
                    String.format(
                            Locale.ROOT,
                            "Формируем блок %d из %d: занятия %d–%d.",
                            batch,
                            TOTAL_BATCHES,
                            startDay,
                            endDay
                    )
            );

            String assignmentsText = buildAssignmentsText(
                    dailyAssignments,
                    selectedSkills,
                    startDay,
                    endDay
            );

            String previousSessions =
                    buildPreviousSessionsSummary(allSessions);

            String userPrompt = buildBatchPrompt(
                    professionName,
                    target,
                    schedule,
                    assignmentsText,
                    previousSessions,
                    batch,
                    startDay,
                    endDay
            );

            JsonNode batchRoot = generateValidBatch(
                    system,
                    userPrompt,
                    startDay,
                    endDay,
                    dailyAssignments,
                    priorityOrder,
                    schedule,
                    batch
            );

            JsonNode batchSessions = batchRoot.path("sessions");

            if (batch == 1) {
                finalRoot.setAll(
                        (ObjectNode) batchRoot.deepCopy()
                );
            }

            // Добавляем только проверенные занятия.
            for (JsonNode session : batchSessions) {

                totalDurationMinutes += session
                        .path("duration_minutes")
                        .asInt();

                allSessions.add(session.deepCopy());
            }

            showProgress(
                    String.format(
                            Locale.ROOT,
                            "Блок %d из %d готов. Сформировано занятий: %d из %d.",
                            batch,
                            TOTAL_BATCHES,
                            allSessions.size(),
                            TOTAL_SESSIONS
                    )
            );
        }

        if (allSessions.size() != TOTAL_SESSIONS) {
            throw new IOException(
                    "Не удалось сформировать полный учебный план."
            );
        }

        showProgress(
                "Проверяем последовательность занятий и соответствие навыков..."
        );

        validateFinalPlan(
                allSessions,
                dailyAssignments,
                priorityOrder
        );

        showProgress(
                "Проверяем ссылки на учебные материалы..."
        );

        // Проверяем все URL и заменяем неработающие
        // ссылками на поиск подходящих материалов.
        repairMaterials(allSessions);

        finalRoot.set("sessions", allSessions);

        finalRoot.put(
                "estimated_total_hours",
                Math.round(
                        totalDurationMinutes / 60.0 * 10.0
                ) / 10.0
        );

        finalRoot.put("total_sessions", TOTAL_SESSIONS);
        finalRoot.put("total_batches", TOTAL_BATCHES);
        finalRoot.put("covered_skills", selectedSkills.size());

        showProgress(
                "Сохраняем готовую траекторию обучения..."
        );

        // Сохраняем только полностью готовый план.
        repository.save(
                userId,
                target.roleId(),
                target.grade().name(),
                schedule,
                mapper.writeValueAsString(finalRoot)
        );

        System.out.println();
        System.out.println("============================================");
        System.out.println("ТРАЕКТОРИЯ ОБУЧЕНИЯ УСПЕШНО СОЗДАНА");
        System.out.println("Всего блоков: " + TOTAL_BATCHES);
        System.out.println("Всего занятий: " + allSessions.size());
        System.out.println(
                "Изучаемых навыков: " + selectedSkills.size()
        );

        System.out.printf(
                Locale.ROOT,
                "Общая продолжительность: %.1f ч%n",
                totalDurationMinutes / 60.0
        );

        System.out.println("============================================");
    }

    /**
     * Выводит пользователю информационное сообщение.
     */
    private void showProgress(String message) {
        System.out.println();
        System.out.println("⏳ " + message);
    }

    /**
     * Выбирает навыки для 30 занятий.
     */
    private List<RoleProfileSkill> selectSkillsForPlan(
            List<RoleProfileSkill> gaps
    ) {

        int count = Math.min(gaps.size(), TOTAL_SESSIONS);

        return new ArrayList<>(
                gaps.subList(0, count)
        );
    }

    /**
     * Распределяет 30 занятий между навыками.
     *
     * Сначала каждому навыку выделяется одно занятие.
     * Остальные распределяются пропорционально весу и разнице уровней.
     *
     * Распределение строго последовательное:
     * после перехода к следующему навыку возврата назад нет.
     */
    private List<Long> distributeSkills(
            List<RoleProfileSkill> skills,
            Map<Long, UserSkill> actual
    ) {

        if (skills.isEmpty()) {
            throw new IllegalArgumentException(
                    "Нет навыков для распределения."
            );
        }

        int[] counts = new int[skills.size()];

        Arrays.fill(counts, 1);

        int remaining = TOTAL_SESSIONS - skills.size();

        double totalWeight = 0;

        double[] weights = new double[skills.size()];

        for (int i = 0; i < skills.size(); i++) {

            RoleProfileSkill skill = skills.get(i);

            UserSkill current = actual.get(skill.skillId());

            int level = current == null
                    ? 0
                    : current.level();

            double gap = Math.max(
                    1,
                    skill.requiredLevel() - level
            );

            weights[i] = Math.max(
                    0.01,
                    skill.weight() * gap
            );

            totalWeight += weights[i];
        }

        int allocated = 0;

        double[] remainders = new double[skills.size()];

        for (int i = 0; i < skills.size(); i++) {

            double exact = remaining
                    * weights[i] / totalWeight;

            int whole = (int) Math.floor(exact);

            counts[i] += whole;
            allocated += whole;

            remainders[i] = exact - whole;
        }

        int left = remaining - allocated;

        while (left > 0) {

            int bestIndex = 0;

            for (int i = 1; i < remainders.length; i++) {
                if (remainders[i] > remainders[bestIndex]) {
                    bestIndex = i;
                }
            }

            counts[bestIndex]++;
            remainders[bestIndex] = -1;

            left--;
        }

        List<Long> result = new ArrayList<>();

        for (int i = 0; i < skills.size(); i++) {

            long skillId = skills.get(i).skillId();

            for (int j = 0; j < counts[i]; j++) {
                result.add(skillId);
            }
        }

        if (result.size() != TOTAL_SESSIONS) {
            throw new IllegalStateException(
                    "Ошибка распределения занятий."
            );
        }

        return result;
    }

    //Формирует назначения навыков по дням.
    private String buildAssignmentsText(
            List<Long> assignments,
            List<RoleProfileSkill> skills,
            int startDay,
            int endDay
    ) {

        Map<Long, RoleProfileSkill> skillMap = new HashMap<>();

        for (RoleProfileSkill skill : skills) {
            skillMap.put(skill.skillId(), skill);
        }

        StringBuilder result = new StringBuilder();

        for (int day = startDay; day <= endDay; day++) {

            long skillId = assignments.get(day - 1);

            RoleProfileSkill skill = skillMap.get(skillId);

            result.append("ДЕНЬ ")
                    .append(day)
                    .append("\n");

            result.append("ОБЯЗАТЕЛЬНЫЙ skill_id: ")
                    .append(skillId)
                    .append("\n");

            result.append("Название навыка: ")
                    .append(dictionary.nameOf(skillId))
                    .append("\n");

            result.append("Приоритет: ")
                    .append(skills.indexOf(skill) + 1)
                    .append("\n");

            result.append("Целевой уровень: ")
                    .append(skill.requiredLevel())
                    .append("/6\n\n");
        }

        return result.toString();
    }

    //Формирует историю предыдущих занятий.
    private String buildPreviousSessionsSummary(
            ArrayNode sessions
    ) {

        if (sessions.isEmpty()) {
            return "Предыдущих занятий нет. Это первый блок.";
        }

        StringBuilder result = new StringBuilder();

        for (JsonNode session : sessions) {

            result.append("День ")
                    .append(session.path("day").asInt())
                    .append("; skill_id=")
                    .append(session.path("skill_id").asLong())
                    .append("; навык=")
                    .append(session.path("skill_name").asText(""))
                    .append("; тема=")
                    .append(session.path("title").asText(""))
                    .append("; изученные темы=");

            JsonNode topics = session.path("topics");

            if (topics.isArray()) {
                for (JsonNode topic : topics) {
                    result.append(topic.asText()).append("; ");
                }
            }

            result.append("\n");
        }

        return result.toString();
    }

    //Формирует промпт одного блока.
    private String buildBatchPrompt(
            String professionName,
            UserTarget target,
            LearningScheduleOption schedule,
            String assignmentsText,
            String previousSessions,
            int batch,
            int startDay,
            int endDay
    ) {

        return """
                Ты создаёшь профессиональную учебную траекторию.

                Профессия: %s
                Грейд: %s
                Режим: %s

                Сессий в неделю: %d
                Максимальная длительность занятия: %d минут
                Недельная нагрузка: %d минут

                ТЕКУЩИЙ БЛОК: %d из %d.
                Создай ровно 5 занятий.
                Дни: %d, %d, %d, %d, %d.

                ==========================================
                ОБЯЗАТЕЛЬНОЕ РАСПРЕДЕЛЕНИЕ НАВЫКОВ
                ==========================================

                %s

                Java уже назначила навык каждому дню.

                ТВОЯ ЗАДАЧА — СОЗДАТЬ СОДЕРЖАНИЕ ЗАНЯТИЙ.

                Запрещено:
                1. Менять skill_id.
                2. Переносить навык на другой день.
                3. Самостоятельно выбирать другие навыки.
                4. Использовать skill_id, отсутствующий в назначениях.

                Для каждого дня обязательно используй именно
                тот skill_id, который указан для этого дня.

                ==========================================
                ПРЕДЫДУЩИЕ ЗАНЯТИЯ
                ==========================================

                %s

                Не повторяй темы и практические задания
                предыдущих занятий.

                ==========================================
                ТРЕБОВАНИЯ К ЗАНЯТИЯМ
                ==========================================

                1. Каждое занятие посвящено одному навыку.
                2. skill_name должен соответствовать назначенному навыку.
                3. Создавай последовательную программу обучения.
                4. Указывай конкретные темы.
                5. Добавляй практическое задание.
                6. Для каждого занятия подбери от 2 до 3 конкретных
                   бесплатных учебных материалов.
                
                7. Приоритет источников:
                   - официальная документация;
                   - Stepik;
                   - freeCodeCamp;
                   - MDN Web Docs;
                   - Microsoft Learn;
                   - Coursera (только бесплатные материалы);
                   - университетские образовательные ресурсы.
                
                8. Каждый материал должен:
                   - непосредственно относиться к теме занятия;
                   - соответствовать уровню обучающегося;
                   - содержать объяснение темы или практическое обучение;
                   - вести непосредственно на страницу материала,
                     а не на главную страницу сайта.
                
                9. Запрещено использовать:
                   - Google Search;
                   - Яндекс Поиск;
                   - Bing Search;
                   - любые поисковые запросы вместо материалов;
                   - главные страницы сайтов без конкретного учебного содержания.
                
                10. Если ты не уверен в существовании конкретной страницы,
                    не добавляй её в список.
                
                11. Для каждого материала обязательно укажи:
                    - title — название материала;
                    - url — прямая ссылка;
                    - source — название образовательной платформы;
                    - description — что именно изучит пользователь.
                
                12. Не выдумывай URL. Возвращай только конкретные
                    страницы учебных материалов.
                13. Длительность не должна превышать %d минут.
                14. Значения day должны идти строго подряд.
                15. Верни ровно 5 занятий.

                Верни исключительно корректный JSON.
                Не используй Markdown и пояснения.

                Все ключи и строковые значения — в двойных кавычках.
                Сохраняй структуру системного промпта.
                Обязательно поле sessions.
                """.formatted(
                professionName,
                target.grade(),
                schedule.title(),
                schedule.sessionsPerWeek(),
                schedule.minutesPerSession(),
                schedule.weeklyMinutes(),
                batch,
                TOTAL_BATCHES,
                startDay,
                startDay + 1,
                startDay + 2,
                startDay + 3,
                startDay + 4,
                assignmentsText,
                previousSessions,
                schedule.minutesPerSession()
        );
    }

    /**
     * Генерирует и проверяет один блок.
     * Пользователю не показывается ответ GigaChat.
     */
    private JsonNode generateValidBatch(
            String system,
            String user,
            int startDay,
            int endDay,
            List<Long> assignments,
            Map<Long, Integer> priorityOrder,
            LearningScheduleOption schedule,
            int batchNumber
    ) throws IOException, InterruptedException {

        IOException lastError = null;

        for (int attempt = 1;
             attempt <= MAX_ATTEMPTS;
             attempt++) {

            String currentPrompt = user;

            if (attempt > 1) {

                showProgress(
                        "Корректируем блок " + batchNumber
                                + ". Повторная генерация "
                                + attempt + " из " + MAX_ATTEMPTS + "."
                );

                currentPrompt += """

                        ПРЕДЫДУЩИЙ ОТВЕТ НЕ ПРОШЁЛ ПРОВЕРКУ.

                        Причина:
                        %s

                        Исправь ответ.

                        ВАЖНО:
                        - Не меняй назначенные Java skill_id.
                        - Верни ровно 5 занятий.
                        - Сохрани дни.
                        - Проверь duration_minutes.
                        - Проверь topics.
                        - Не придумывай URL.
                        - Верни только JSON.

                        """.formatted(
                        lastError == null
                                ? "Ошибка проверки."
                                : lastError.getMessage()
                );
            }

            try {

                String response = gigaChat.chat(
                        system,
                        currentPrompt,
                        0.2,
                        12000
                );

                // Ответ модели никогда не выводится пользователю.
                String json = extractJson(response);

                JsonNode root = mapper.readTree(json);

                if (root == null || !root.isObject()) {
                    throw new IOException(
                            "Некорректная структура ответа."
                    );
                }

                JsonNode sessions = root.path("sessions");

                if (!sessions.isArray()) {
                    throw new IOException(
                            "Отсутствует массив sessions."
                    );
                }

                if (sessions.size() != BATCH_SIZE) {
                    throw new IOException(
                            "Некорректное количество занятий."
                    );
                }

                validateBatch(
                        sessions,
                        startDay,
                        endDay,
                        assignments,
                        priorityOrder,
                        schedule
                );

                return root;

            } catch (IOException e) {

                lastError = e;

                if (attempt < MAX_ATTEMPTS) {
                    continue;
                }

            } catch (RuntimeException e) {

                lastError = new IOException(
                        "Ошибка обработки ответа модели.",
                        e
                );

                if (attempt < MAX_ATTEMPTS) {
                    continue;
                }
            }
        }

        throw new IOException(
                "Не удалось сформировать блок занятий "
                        + startDay + "–" + endDay
                        + ". Попробуйте создать учебную траекторию позже.",
                lastError
        );
    }

    //Проверяет соответствие занятий назначениям Java.
    private void validateBatch(
            JsonNode sessions,
            int startDay,
            int endDay,
            List<Long> assignments,
            Map<Long, Integer> priorityOrder,
            LearningScheduleOption schedule
    ) throws IOException {

        for (int i = 0; i < sessions.size(); i++) {

            JsonNode session = sessions.get(i);

            int expectedDay = startDay + i;

            int actualDay = session.path("day").asInt(-1);

            if (actualDay != expectedDay) {
                throw new IOException(
                        "Неверный номер дня."
                );
            }

            long expectedSkillId =
                    assignments.get(expectedDay - 1);

            long actualSkillId =
                    session.path("skill_id").asLong(-1);

            if (actualSkillId != expectedSkillId) {
                throw new IOException(
                        "Неверный skill_id в дне " + actualDay
                );
            }

            if (!priorityOrder.containsKey(actualSkillId)) {
                throw new IOException(
                        "Неизвестный skill_id."
                );
            }

            if (!session.path("title").isTextual()
                    || session.path("title").asText().isBlank()) {
                throw new IOException(
                        "Отсутствует название занятия."
                );
            }

            if (!session.path("skill_name").isTextual()
                    || session.path("skill_name").asText().isBlank()) {
                throw new IOException(
                        "Отсутствует название навыка."
                );
            }

            int duration = session
                    .path("duration_minutes")
                    .asInt(0);

            if (duration < 1
                    || duration > schedule.minutesPerSession()) {
                throw new IOException(
                        "Некорректная длительность занятия."
                );
            }

            if (!session.path("topics").isArray()
                    || session.path("topics").isEmpty()) {
                throw new IOException(
                        "Отсутствуют темы занятия."
                );
            }

            JsonNode materials = session.path("materials");

            if (!materials.isMissingNode()
                    && !materials.isArray()) {
                throw new IOException(
                        "Некорректная структура материалов."
                );
            }

            if (session.has("practice")
                    && !session.path("practice").isTextual()) {
                throw new IOException(
                        "Некорректное практическое задание."
                );
            }
        }

        if (sessions.get(0).path("day").asInt() != startDay
                || sessions.get(BATCH_SIZE - 1)
                .path("day").asInt() != endDay) {
            throw new IOException(
                    "Некорректный диапазон дней."
            );
        }
    }

    //Проверяет весь готовый план.
    private void validateFinalPlan(
            ArrayNode sessions,
            List<Long> assignments,
            Map<Long, Integer> priorityOrder
    ) throws IOException {

        if (sessions.size() != TOTAL_SESSIONS) {
            throw new IOException(
                    "Количество занятий не равно 30."
            );
        }

        int previousPriority = -1;

        for (int i = 0; i < sessions.size(); i++) {

            JsonNode session = sessions.get(i);

            int day = i + 1;

            if (session.path("day").asInt(-1) != day) {
                throw new IOException(
                        "Нарушена последовательность дней."
                );
            }

            long skillId =
                    session.path("skill_id").asLong(-1);

            if (skillId != assignments.get(i)) {
                throw new IOException(
                        "Нарушено назначение навыка в дне " + day
                );
            }

            Integer priority = priorityOrder.get(skillId);

            if (priority == null) {
                throw new IOException(
                        "Неизвестный навык в итоговом плане."
                );
            }

            if (priority < previousPriority) {
                throw new IOException(
                        "Нарушен порядок приоритетов."
                );
            }

            previousPriority = priority;
        }
    }


    /**
     * Проверяет материалы всех занятий.
     *
     * Если ссылка не существует, недоступна или некорректна,
     * вместо неё устанавливается ссылка на поиск материала.
     *
     * В результате пользователь всегда получает кликабельный URL.
     */
    private void repairMaterials(
            ArrayNode sessions
    ) {

        int repairedCount = 0;

        for (JsonNode sessionNode : sessions) {

            if (!(sessionNode instanceof ObjectNode session)) {
                continue;
            }

            ArrayNode materials;

            JsonNode materialsNode = session.path("materials");

            if (materialsNode.isArray()) {
                materials = (ArrayNode) materialsNode;
            } else {
                materials = mapper.createArrayNode();
                session.set("materials", materials);
            }

            String skillName = session
                    .path("skill_name")
                    .asText("IT");

            String sessionTitle = session
                    .path("title")
                    .asText("Обучение");

            JsonNode topics = session.path("topics");

            if (materials.isEmpty()) {

                String topic = topics.isArray()
                        && !topics.isEmpty()
                        ? topics.get(0).asText()
                        : sessionTitle;

                ObjectNode material = mapper.createObjectNode();

                material.put(
                        "title",
                        "Найти учебный материал: " + topic
                );

                material.put(
                        "url",
                        buildSearchUrl(skillName, topic)
                );

                materials.add(material);

                repairedCount++;

                continue;
            }

            for (JsonNode materialNode : materials) {

                if (!(materialNode instanceof ObjectNode material)) {
                    continue;
                }

                String title = material
                        .path("title")
                        .asText("");

                if (title.isBlank()) {
                    title = sessionTitle;
                    material.put("title", title);
                }

                String url = material
                        .path("url")
                        .asText("");

                boolean valid = isValidUrl(url)
                        && isUrlReachable(url);

                if (!valid) {

                    String replacementUrl = buildSearchUrl(
                            skillName,
                            title
                    );

                    material.put("url", replacementUrl);

                    repairedCount++;
                }
            }
        }

        showProgress(
                repairedCount == 0
                        ? "Проверка материалов завершена. Все ссылки прошли проверку."
                        : "Проверка завершена. Исправлено ссылок: "
                        + repairedCount + "."
        );
    }

    /**
     * Проверяет доступность страницы через HTTP.
     *
     * Сначала выполняется HEAD.
     * Если сервер не поддерживает HEAD, выполняется GET.
     */
    private boolean isUrlReachable(String url) {

        if (url == null || url.isBlank()) {
            return false;
        }

        Boolean cached = urlCache.get(url);

        if (cached != null) {
            return cached;
        }

        boolean result = checkHttpUrl(url);

        urlCache.put(url, result);

        return result;
    }

    private boolean checkHttpUrl(String url) {

        HttpURLConnection connection = null;

        try {

            URL address = URI.create(url).toURL();

            connection = (HttpURLConnection) address.openConnection();

            connection.setRequestMethod("HEAD");
            connection.setInstanceFollowRedirects(true);
            connection.setConnectTimeout(CONNECT_TIMEOUT);
            connection.setReadTimeout(READ_TIMEOUT);

            connection.setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (compatible; LearningPlanBot/1.0)"
            );

            int responseCode = connection.getResponseCode();

            if (responseCode >= 200 && responseCode < 400) {
                return true;
            }

        } catch (Exception ignored) {

        } finally {

            if (connection != null) {
                connection.disconnect();
            }
        }

        connection = null;

        try {

            URL address = URI.create(url).toURL();

            connection = (HttpURLConnection) address.openConnection();

            connection.setRequestMethod("GET");
            connection.setInstanceFollowRedirects(true);
            connection.setConnectTimeout(CONNECT_TIMEOUT);
            connection.setReadTimeout(READ_TIMEOUT);

            connection.setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (compatible; LearningPlanBot/1.0)"
            );

            connection.setRequestProperty(
                    "Range",
                    "bytes=0-0"
            );

            int responseCode = connection.getResponseCode();

            return responseCode >= 200 && responseCode < 400;

        } catch (Exception ignored) {

            return false;

        } finally {

            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /**
     * Формирует гарантированно корректный URL поискового запроса.
     *
     * Google Search используется как резервный вариант,
     * если конкретная страница материала недоступна.
     */
    private String buildSearchUrl(
            String skillName,
            String materialTitle
    ) {

        String query = skillName + " "
                + materialTitle
                + " бесплатное обучение документация";

        return "https://www.google.com/search?q="
                + URLEncoder.encode(
                query,
                StandardCharsets.UTF_8
        );
    }

    //Проверяет структуру URL.
    private boolean isValidUrl(String url) {

        if (url == null || url.isBlank()) {
            return false;
        }

        if (url.chars().anyMatch(Character::isWhitespace)) {
            return false;
        }

        try {

            URI uri = URI.create(url);

            String scheme = uri.getScheme();

            return scheme != null
                    && (scheme.equalsIgnoreCase("https")
                    || scheme.equalsIgnoreCase("http"))
                    && uri.getHost() != null;

        } catch (IllegalArgumentException e) {

            return false;
        }
    }

    //Извлекает JSON из ответа GigaChat.
    private String extractJson(String response)
            throws IOException {

        if (response == null || response.isBlank()) {
            throw new IOException(
                    "GigaChat вернул пустой ответ."
            );
        }

        String text = response.trim();

        if (text.startsWith("```")) {

            text = text.replaceFirst(
                    "^```(?:json)?\\s*",
                    ""
            );

            text = text.replaceFirst(
                    "\\s*```$",
                    ""
            );
        }

        int start = text.indexOf('{');

        if (start < 0) {
            throw new IOException(
                    "GigaChat не вернул JSON."
            );
        }

        int depth = 0;
        boolean insideString = false;
        boolean escaped = false;

        for (int i = start; i < text.length(); i++) {

            char c = text.charAt(i);

            if (insideString) {

                if (escaped) {
                    escaped = false;
                    continue;
                }

                if (c == '\\') {
                    escaped = true;
                    continue;
                }

                if (c == '"') {
                    insideString = false;
                }

                continue;
            }

            if (c == '"') {
                insideString = true;
                continue;
            }

            if (c == '{') {
                depth++;
            }

            if (c == '}') {

                depth--;

                if (depth == 0) {
                    return text.substring(start, i + 1);
                }

                if (depth < 0) {
                    throw new IOException(
                            "Некорректная структура JSON."
                    );
                }
            }
        }

        throw new IOException(
                "JSON не завершён."
        );
    }


    //Возвращает сохранённый план.
    public Optional<LearningPlanRepository.SavedLearningPlan> find(
            long userId
    ) {
        return repository.find(userId);
    }

    public void print(long userId, boolean full) {

        LearningPlanRepository.SavedLearningPlan saved =
                repository.find(userId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Учебный план ещё не создан. "
                                        + "Выберите профессию или "
                                        + "выполните learning time."
                        ));

        try {

            JsonNode root = mapper.readTree(
                    saved.planJson()
            );

            JsonNode sessions = root.path("sessions");

            int count = sessions.size();

            int shown = full
                    ? count
                    : Math.min(BATCH_SIZE, count);

            String roleName = roleCatalog.all().stream()
                    .filter(r -> r.id().equals(saved.roleId()))
                    .map(RoleInfo::name)
                    .findFirst()
                    .orElse(saved.roleId());

            System.out.println();

            System.out.println(
                    "╔══════════════════════════════════════════════════════════╗"
            );

            System.out.printf(
                    "  УЧЕБНАЯ ТРАЕКТОРИЯ — %s (%s)%n",
                    roleName,
                    saved.grade()
            );

            System.out.println(
                    "  Режим: " + saved.schedule().title()
            );

            System.out.printf(
                    "  Всего занятий: %d | Показано: %d из %d%n",
                    count,
                    shown,
                    count
            );

            System.out.println(
                    "╚══════════════════════════════════════════════════════════╝"
            );

            if (root.has("estimated_total_hours")) {

                System.out.printf(
                        Locale.ROOT,
                        "Оценка общего времени: %.1f ч%n",
                        root.path("estimated_total_hours").asDouble()
                );
            }

            for (int i = 0; i < shown; i++) {

                JsonNode s = sessions.get(i);

                System.out.println();

                System.out.printf(
                        "┌─ ЗАНЯТИЕ %d · %d мин ─────────────────────────────────────%n",
                        s.path("day").asInt(i + 1),
                        s.path("duration_minutes").asInt()
                );

                System.out.println(
                        "│ " + s.path("skill_name").asText("Навык")
                );

                System.out.println(
                        "│ " + s.path("title").asText("Тема занятия")
                );

                JsonNode topics = s.path("topics");

                if (topics.isArray()) {

                    for (JsonNode topic : topics) {
                        System.out.println(
                                "│  • " + topic.asText()
                        );
                    }
                }

                String practice = s
                        .path("practice")
                        .asText("");

                if (!practice.isBlank()) {
                    System.out.println(
                            "│ Практика: " + practice
                    );
                }

                JsonNode materials = s.path("materials");

                if (materials.isArray() && !materials.isEmpty()) {

                    System.out.println("│ Материалы:");

                    for (JsonNode material : materials) {

                        System.out.printf(
                                "│  - %s: %s%n",
                                material.path("title")
                                        .asText("Материал"),
                                material.path("url").asText()
                        );
                    }
                }

                System.out.println(
                        "└────────────────────────────────────────────────────────"
                );
            }

            if (!full && count > shown) {

                System.out.printf(
                        "%nПоказаны первые %d занятий из %d. "
                                + "Полный план: my trajectory full%n",
                        shown,
                        count
                );

            } else if (full) {

                System.out.println(
                        "\nПлан показан полностью."
                );
            }

        } catch (IOException e) {

            throw new IllegalStateException(
                    "Не удалось прочитать сохранённый план.",
                    e
            );
        }
    }
}