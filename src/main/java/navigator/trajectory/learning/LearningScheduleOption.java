package navigator.trajectory.learning;

//Режим занятий: число учебных дней и длительность одной сессии
public record LearningScheduleOption(String id, String title, int sessionsPerWeek, int minutesPerSession) {
    public int weeklyMinutes() { return sessionsPerWeek * minutesPerSession; }

    public static final LearningScheduleOption[] OPTIONS = {
        new LearningScheduleOption("LIGHT_DAILY", "30 минут каждый день — 3,5 часа в неделю", 7, 30),
        new LearningScheduleOption("ONE_HOUR_3_DAYS", "1 час, 3 раза в неделю — 3 часа", 3, 60),
        new LearningScheduleOption("ONE_HOUR_5_DAYS", "1 час, 5 дней в неделю — 5 часов", 5, 60),
        new LearningScheduleOption("ONE_HOUR_DAILY", "1 час каждый день — 7 часов в неделю", 7, 60),
        new LearningScheduleOption("THREE_DAYS_90", "1 час 30 минут, 3 раза в неделю — 4,5 часа", 3, 90),
        new LearningScheduleOption("FIVE_DAYS_90", "1 час 30 минут, 5 дней в неделю — 7,5 часа", 5, 90),
        new LearningScheduleOption("TWO_DAYS_2H", "2 часа, 2 раза в неделю — 4 часа", 2, 120),
        new LearningScheduleOption("THREE_DAYS_2H", "2 часа, 3 раза в неделю — 6 часов", 3, 120),
        new LearningScheduleOption("FIVE_DAYS_2H", "2 часа, 5 дней в неделю — 10 часов", 5, 120),
        new LearningScheduleOption("TWO_DAYS_3H", "3 часа, 2 раза в неделю — 6 часов", 2, 180),
        new LearningScheduleOption("THREE_DAYS_3H", "3 часа, 3 раза в неделю — 9 часов", 3, 180),
        new LearningScheduleOption("FLEX_15H", "Интенсив — 15 часов в неделю", 5, 180)
    };

    public static LearningScheduleOption byNumber(int number) {
        if (number < 1 || number > OPTIONS.length) throw new IllegalArgumentException("Выберите вариант от 1 до " + OPTIONS.length);
        return OPTIONS[number - 1];
    }
}
