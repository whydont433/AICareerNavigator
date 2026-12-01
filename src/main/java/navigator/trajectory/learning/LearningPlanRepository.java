package navigator.trajectory.learning;

import java.util.Optional;

public interface LearningPlanRepository {
    void save(long userId, String roleId, String grade, LearningScheduleOption schedule, String planJson);
    Optional<SavedLearningPlan> find(long userId);
    record SavedLearningPlan(String roleId, String grade, LearningScheduleOption schedule, String planJson) {}
}
