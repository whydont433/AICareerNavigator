package navigator.testing;

/**
 * Событие завершения контрольного теста (модуль 4.5 -> модуль 4.2).
 */
public record TestCompleted(
        long userId,
        long skillId,
        int testLevel,
        int correct,
        int total
) {
}
