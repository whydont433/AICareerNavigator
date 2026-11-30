package navigator.testing;

import java.time.LocalDateTime;

public record TestAttempt(
        long id,
        long userId,
        long skillId,
        int targetLevel,
        int levelFrom,
        int levelTo,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        int correct,
        int total,
        Integer testLevel,
        String status
) {
}
