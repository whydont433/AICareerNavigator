package navigator.testing;

import java.util.List;

public record TestQuestion(
        long id,
        long skillId,
        int level,
        String question,
        List<String> options,
        int correctIndex,
        String explanation,
        String topic,
        String source
) {
    public TestQuestion {
        options = List.copyOf(options);
    }
}
