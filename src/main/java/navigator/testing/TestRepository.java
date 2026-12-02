package navigator.testing;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface TestRepository {

    List<TestQuestion> findUnseenQuestions(long userId, long skillId, int level, int limit);

    List<TestQuestion> findSeenQuestions(long userId, long skillId, int level, Set<Long> excludeIds, int limit);

    List<String> findExistingQuestionTexts(long skillId, int limit);

    List<TestQuestion> saveQuestions(long skillId, List<TestQuestion> questions, String source);

    void saveBankQuestionsIfAbsent(long skillId, List<TestQuestion> questions);

    long createAttempt(long userId, long skillId, int targetLevel, int levelFrom, int levelTo, int total);

    void saveAnswer(long attemptId, long questionId, Integer chosenOption, boolean isCorrect);

    void completeAttempt(long attemptId, int correct, int total, int testLevel);

    void abandonAttempt(long attemptId);

    Optional<Integer> findLastTestLevel(long userId, long skillId);
}
