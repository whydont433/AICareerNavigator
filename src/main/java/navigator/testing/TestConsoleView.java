package navigator.testing;

import java.util.stream.Collectors;

public class TestConsoleView {

    private static final int SKILL_SEGMENTS = 6;
    private static final String GREEN = "\u001b[32m";
    private static final String RED = "\u001b[31m";
    private static final String RESET = "\u001b[0m";

    private final boolean styled;

    public TestConsoleView() {
        this(System.console() != null
                && System.getenv("NO_COLOR") == null
                && !"dumb".equalsIgnoreCase(System.getenv("TERM")));
    }

    public TestConsoleView(boolean styled) {
        this.styled = styled;
    }

    public void printResult(TestRunResult result) {
        System.out.println();
        System.out.printf("Результат теста: %s — верно %d из %d%n",
                result.skillName(), result.correct(), result.total());

        for (TestRunResult.LevelStat stat : result.levelStats()) {
            String mark = stat.passed() ? color("✅", GREEN) : color("❌", RED);
            System.out.printf("  Уровень %d  %s  %d/%d%n",
                    stat.level(), mark, stat.correct(), stat.total());
        }

        String bar = "[" + bar(result.testLevel(), SKILL_SEGMENTS) + "]";
        if (result.requiredLevel() != null) {
            boolean enough = result.testLevel() >= result.requiredLevel();
            String mark = enough ? color("✓", GREEN) : color("✗", RED);
            System.out.printf("Уровень по тесту: %d из 6  %s  %d/%d %s%n",
                    result.testLevel(), bar, result.testLevel(), result.requiredLevel(), mark);
        } else {
            System.out.printf("Уровень по тесту: %d из 6  %s%n",
                    result.testLevel(), bar);
        }

        if (!result.wrongAnswers().isEmpty()) {
            System.out.println("\nРазбор ошибок:");
            for (int i = 0; i < result.wrongAnswers().size(); i++) {
                TestRunResult.WrongAnswer w = result.wrongAnswers().get(i);
                System.out.printf("%d. [Уровень %d | %s] %s%n",
                        i + 1, w.level(), w.topic(), w.question());
                System.out.println("   Ваш ответ: " + color(w.chosenText(), RED));
                System.out.println("   Верный ответ: " + color(w.correctText(), GREEN));
                System.out.println("   Пояснение: " + w.explanation());
            }
        }

        if (!result.topicsToReview().isEmpty()) {
            String topics = result.topicsToReview().stream()
                    .map(t -> t.topic() + " (" + t.errors() + ")")
                    .collect(Collectors.joining(", "));
            System.out.println("\nТемы для повторения: " + topics);
        }
    }

    public void printBossOutcome(boolean victory, String details) {
        System.out.println();
        if (victory) {
            System.out.println(color("Босс побеждён! 🎉" + details, GREEN));
        } else {
            System.out.println(color("Босс не побеждён. 😢" + details, RED));
        }
    }

    private String bar(int filled, int total) {
        int clamped = Math.max(0, Math.min(total, filled));
        String full = styled ? "█" : "🟩";
        String empty = styled ? "░" : "⬜";
        return full.repeat(clamped) + empty.repeat(total - clamped);
    }

    private String color(String text, String ansi) {
        return styled ? ansi + text + RESET : text;
    }
}
