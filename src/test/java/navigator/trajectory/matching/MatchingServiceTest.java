package navigator.trajectory.matching;

import navigator.common.Grade;
import navigator.trajectory.api.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class MatchingServiceTest {
    @Test
    void matchResultCorrectly() {
        MatchingService service = new MatchingService(null, null);
        RoleProfile profile = new RoleProfile(
                "Penguin-flipper", Grade.SENIOR,
                List.of(
                        new RoleProfileSkill(1L, 0.5, 4),
                        new RoleProfileSkill(2L, 0.5, 2)
                ),
                10, LocalDateTime.now()
        );
        List<UserSkill> userSkills = List.of(
                new UserSkill(1, 4, SkillSource.MANUAL, null, null, LocalDateTime.now())
        );
        MatchResult result = service.calculate(profile, userSkills);

        //Навык 1: 4/4 = 1. Вес = 0.5.
        //Навык 2: вообще не умеет. 0/2=0 Вес = 0.5.
        //В итоге ((0.5*1 + 0.5*0)/1)*100 = 50%
        assertEquals(50.0, result.matchPercent(), 0.01);
        assertEquals(1, result.strengths().size());
        assertEquals(1, result.gaps().size());
        assertEquals(1, result.unfilledSkillIds().size());
        assertEquals(2L, result.unfilledSkillIds().get(0));
    }
    @Test
    void shouldMarkSkillAsBlockingGap() {
        MatchingService service = new MatchingService(null, null);
        RoleProfile profile = new RoleProfile(
                "Penguin-flipper", Grade.SENIOR,
                List.of(new RoleProfileSkill(1, 0.81, 6)),
                5, LocalDateTime.now()
        );
        List<UserSkill> userSkills = List.of(
                new UserSkill(1L, 2, SkillSource.MANUAL, null, null, LocalDateTime.now())
        );

        MatchResult result = service.calculate(profile, userSkills);
        // Вес >= 0.8 и покрытие <0.5 -> должен быть блокирующим
        assertEquals(1, result.blockingGaps().size());
        assertEquals(1, result.blockingGaps().get(0).skillId());
    }
}
