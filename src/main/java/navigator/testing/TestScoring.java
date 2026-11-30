package navigator.testing;

import java.util.Map;

public final class TestScoring {

    private TestScoring() {
    }

    public record LevelWindow(int from, int to) {
    }

    /**
     * Целевой уровень t: r из профиля роли, иначе текущий u, при u = 0 -> 2.
     */
    public static int resolveTargetLevel(Integer roleRequiredLevel, Integer userCurrentLevel) {
        if (roleRequiredLevel != null && roleRequiredLevel >= 1 && roleRequiredLevel <= 6) {
            return roleRequiredLevel;
        }
        if (userCurrentLevel != null && userCurrentLevel >= 1 && userCurrentLevel <= 6) {
            return userCurrentLevel;
        }
        return 2;
    }

    /**
     * Окно из трёх уровней [t-1 .. t+1], сдвинутое внутрь границ 1..6.
     */
    public static LevelWindow window(int targetLevel) {
        int t = Math.max(1, Math.min(6, targetLevel));
        if (t <= 1) {
            return new LevelWindow(1, 3);
        }
        if (t >= 6) {
            return new LevelWindow(4, 6);
        }
        return new LevelWindow(t - 1, t + 1);
    }

    /**
     * testLevel = (levelFrom - 1) + число подряд пройденных уровней с нижнего.
     */
    public static int calculateTestLevel(
            int levelFrom,
            int levelTo,
            Map<Integer, Integer> correctByLevel,
            int passThreshold
    ) {
        int passedStreak = 0;
        for (int lvl = levelFrom; lvl <= levelTo; lvl++) {
            int correct = correctByLevel.getOrDefault(lvl, 0);
            if (correct >= passThreshold) {
                passedStreak++;
            } else {
                break;
            }
        }
        return (levelFrom - 1) + passedStreak;
    }
}
