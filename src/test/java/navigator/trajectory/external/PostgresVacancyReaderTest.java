package navigator.trajectory.external;

import navigator.common.Grade;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PostgresVacancyReaderTest {

    @Test
    void findVacanciesForRoleAndGrade() {
        PostgresVacancyReader reader = new PostgresVacancyReader();

        // вакансии для профессии java (с id 1) уровня джуна
        List<VacancyData> vacancies = reader.find("1", Grade.JUNIOR);

        assertNotNull(vacancies);
        assertEquals(3, vacancies.size(), "Должно быть 3 вакансии для java junior");

        assertTrue(vacancies.get(0).analyzed());

        // У 1-й вакансии test_01 есть 3 навыка: java, sql и git
        assertEquals(3, vacancies.get(0).skills().size());
    }

    @Test
    void shouldReturnEmptyListForUnknownRole() {
        PostgresVacancyReader reader = new PostgresVacancyReader();
        List<VacancyData> vacancies = reader.find("993", Grade.SENIOR);
        assertTrue(vacancies.isEmpty());
    }
}