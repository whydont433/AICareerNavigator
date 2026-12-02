package navigator.analysis;

import navigator.skills.SkillRepository;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PostgresVacancyAnalysisRepositoryTest {
    @Test
    void shouldReturnEmptyListWhenAllVacanciesAreAnalyzed() throws Exception {
        // пустышка SkillRepository.
        SkillRepository dummySkillRepo = (connection, skill) -> 0L;

        PostgresVacancyAnalysisRepository repository = new PostgresVacancyAnalysisRepository(dummySkillRepo);
        List<VacancyForAnalysis> unanalyzed = repository.findUnanalyzedVacancies(10);

        assertNotNull(unanalyzed);
        assertTrue(unanalyzed.isEmpty(), "У всех тестовых полей ai_status = TRUE," +
                "поэтому список необработанных вакансий должен быть пуст ");
    }
}