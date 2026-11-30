package navigator.testing;

import java.util.List;

public record TestRunResult(
        long attemptId,
        long userId,
        long skillId,
        String skillName,
        int levelFrom,
        int levelTo,
        int correct,
        int total,
        int testLevel,
        Integer requiredLevel,
        List<LevelStat> levelStats,
        List<WrongAnswer> wrongAnswers,
        List<TopicError> topicsToReview
) {
    public TestRunResult {
        levelStats = List.copyOf(levelStats);
        wrongAnswers = List.copyOf(wrongAnswers);
        topicsToReview = List.copyOf(topicsToReview);
    }

    public record LevelStat(int level, int correct, int total, boolean passed) {
    }

    public record WrongAnswer(
            int level,
            String question,
            String chosenText,
            String correctText,
            String explanation,
            String topic
    ) {
    }

    public record TopicError(String topic, int errors) {
    }
}
