package navigator.trajectory.profile;

import navigator.trajectory.api.UserSkill;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class PostgresUserSkillRepositoryTest {

    @Test
    void findAllSkillsForUser() {
        PostgresUserSkillRepository repository = new PostgresUserSkillRepository();

        // В data.sql у некого alex 4 навыка
        List<UserSkill> skills = repository.findAll(1L);

        assertNotNull(skills);
        assertEquals(4, skills.size(), "У пользователя alex 4 навыка! ");
    }

    @Test
    void findSpecificSkill() {
        PostgresUserSkillRepository repository = new PostgresUserSkillRepository();

        // навык с ID 1 у пользователя 1
        Optional<UserSkill> skill = repository.find(1L, 1L);
        assertTrue(skill.isPresent(), "должен быть навык! ");

        //  у alex навык с айди 1 имеет уровень 2
        assertEquals(2, skill.get().level());
    }

    @Test
    void returnEmptyForUnknownUser() {
        PostgresUserSkillRepository repository = new PostgresUserSkillRepository();

        // должно быть ПУСТО
        List<UserSkill> skills = repository.findAll(993L);

        assertTrue(skills.isEmpty());
    }
}