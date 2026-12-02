package navigator.testing;

import navigator.common.Grade;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

public class TestService {

    public static final int QUESTIONS_PER_LEVEL = 3;
    public static final int PASS_THRESHOLD = 2;
    public static final int BOSS_SKILLS = 3;
    private static final int EXISTING_CONTEXT_LIMIT = 20;

    private final TestRepository repository;
    private final AiTestQuestionGenerator generator;
    private final QuestionBankLoader bankLoader;
    private final List<Consumer<TestCompleted>> listeners = new ArrayList<>();

    public TestService(
            TestRepository repository,
            AiTestQuestionGenerator generator,
            QuestionBankLoader bankLoader
    ) {
        this.repository = repository;
        this.generator = generator;
        this.bankLoader = bankLoader;
    }

    public void onTestCompleted(Consumer<TestCompleted> listener) {
        listeners.add(listener);
    }

    public record PreparedTest(
            long attemptId,
            long skillId,
            String skillName,
            int targetLevel,
            int levelFrom,
            int levelTo,
            List<TestQuestion> questions
    ) {
    }

    public record UserAnswer(TestQuestion question, Integer chosenOption, boolean correct) {
    }

    public Optional<PreparedTest> prepareTest(
            long userId,
            long skillId,
            String skillName,
            String roleName,
            Grade grade,
            int targetLevel
    ) throws InterruptedException {
        bankLoader.seedIfNeeded(skillId, skillName, repository);

        TestScoring.LevelWindow window = TestScoring.window(targetLevel);
        Map<Integer, List<TestQuestion>> byLevel = new LinkedHashMap<>();
        Map<Integer, Integer> needed = new LinkedHashMap<>();
        Set<Long> selectedIds = new HashSet<>();

        for (int lvl = window.from(); lvl <= window.to(); lvl++) {
            List<TestQuestion> unseen = repository.findUnseenQuestions(
                    userId, skillId, lvl, QUESTIONS_PER_LEVEL
            );
            List<TestQuestion> bucket = new ArrayList<>(unseen);
            for (TestQuestion q : bucket) {
                selectedIds.add(q.id());
            }
            byLevel.put(lvl, bucket);
            if (bucket.size() < QUESTIONS_PER_LEVEL) {
                needed.put(lvl, QUESTIONS_PER_LEVEL - bucket.size());
            }
        }

        if (!needed.isEmpty()) {
            List<String> existingTexts = repository.findExistingQuestionTexts(skillId, EXISTING_CONTEXT_LIMIT);
            List<TestQuestion> generated = generator.generate(
                    skillId, skillName, roleName, grade, needed, existingTexts
            );
            if (!generated.isEmpty()) {
                List<TestQuestion> saved = repository.saveQuestions(skillId, generated, "ai");
                for (TestQuestion q : saved) {
                    List<TestQuestion> bucket = byLevel.get(q.level());
                    if (bucket != null && bucket.size() < QUESTIONS_PER_LEVEL && selectedIds.add(q.id())) {
                        bucket.add(q);
                    }
                }
            }
        }

        // Запасной сценарий: добираем из уже виденных / заготовленных вопросов
        for (int lvl = window.from(); lvl <= window.to(); lvl++) {
            List<TestQuestion> bucket = byLevel.get(lvl);
            int missing = QUESTIONS_PER_LEVEL - bucket.size();
            if (missing > 0) {
                List<TestQuestion> fallback = repository.findSeenQuestions(
                        userId, skillId, lvl, selectedIds, missing
                );
                for (TestQuestion q : fallback) {
                    if (selectedIds.add(q.id())) {
                        bucket.add(q);
                    }
                }
            }
            if (bucket.size() < QUESTIONS_PER_LEVEL) {
                return Optional.empty();
            }
        }

        List<TestQuestion> ordered = new ArrayList<>(QUESTIONS_PER_LEVEL * 3);
        for (int lvl = window.from(); lvl <= window.to(); lvl++) {
            ordered.addAll(byLevel.get(lvl));
        }

        long attemptId = repository.createAttempt(
                userId, skillId, targetLevel, window.from(), window.to(), ordered.size()
        );

        return Optional.of(new PreparedTest(
                attemptId, skillId, skillName, targetLevel, window.from(), window.to(), ordered
        ));
    }

    public void saveAnswer(long attemptId, long questionId, Integer chosenOption, boolean correct) {
        repository.saveAnswer(attemptId, questionId, chosenOption, correct);
    }

    public void abandonAttempt(long attemptId) {
        repository.abandonAttempt(attemptId);
    }

    public TestRunResult completeAttempt(
            long userId,
            PreparedTest prepared,
            Integer requiredLevel,
            List<UserAnswer> answers
    ) {
        Map<Integer, Integer> correctByLevel = new HashMap<>();
        Map<Integer, Integer> totalByLevel = new HashMap<>();
        Map<String, Integer> errorsByTopic = new LinkedHashMap<>();
        List<TestRunResult.WrongAnswer> wrongAnswers = new ArrayList<>();

        int totalCorrect = 0;

        for (UserAnswer ans : answers) {
            TestQuestion q = ans.question();
            totalByLevel.merge(q.level(), 1, Integer::sum);
            if (ans.correct()) {
                totalCorrect++;
                correctByLevel.merge(q.level(), 1, Integer::sum);
            } else {
                String chosenText = ans.chosenOption() == null
                        ? "пропущено"
                        : q.options().get(ans.chosenOption());
                String correctText = q.options().get(q.correctIndex());
                wrongAnswers.add(new TestRunResult.WrongAnswer(
                        q.level(), q.question(), chosenText, correctText, q.explanation(), q.topic()
                ));
                errorsByTopic.merge(q.topic(), 1, Integer::sum);
            }
        }

        int testLevel = TestScoring.calculateTestLevel(
                prepared.levelFrom(), prepared.levelTo(), correctByLevel, PASS_THRESHOLD
        );

        List<TestRunResult.LevelStat> levelStats = new ArrayList<>();
        for (int lvl = prepared.levelFrom(); lvl <= prepared.levelTo(); lvl++) {
            int c = correctByLevel.getOrDefault(lvl, 0);
            int t = totalByLevel.getOrDefault(lvl, QUESTIONS_PER_LEVEL);
            levelStats.add(new TestRunResult.LevelStat(lvl, c, t, c >= PASS_THRESHOLD));
        }

        List<TestRunResult.TopicError> topics = errorsByTopic.entrySet().stream()
                .map(e -> new TestRunResult.TopicError(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingInt(TestRunResult.TopicError::errors).reversed()
                        .thenComparing(TestRunResult.TopicError::topic, String.CASE_INSENSITIVE_ORDER))
                .toList();

        repository.completeAttempt(prepared.attemptId(), totalCorrect, answers.size(), testLevel);

        return new TestRunResult(
                prepared.attemptId(),
                userId,
                prepared.skillId(),
                prepared.skillName(),
                prepared.levelFrom(),
                prepared.levelTo(),
                totalCorrect,
                answers.size(),
                testLevel,
                requiredLevel,
                levelStats,
                wrongAnswers,
                topics
        );
    }

    public void publishCompleted(TestRunResult result) {
        TestCompleted event = new TestCompleted(
                result.userId(),
                result.skillId(),
                result.testLevel(),
                result.correct(),
                result.total()
        );
        for (Consumer<TestCompleted> listener : listeners) {
            listener.accept(event);
        }
    }

    public Optional<Integer> findLastTestLevel(long userId, long skillId) {
        return repository.findLastTestLevel(userId, skillId);
    }
}
