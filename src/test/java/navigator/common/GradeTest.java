package navigator.common;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

public class GradeTest {

    @Test
    void parseWorksWellWithValidData() {
        Assertions.assertEquals(Grade.MIDDLE, Grade.parse("middle"));
        assertEquals(Grade.SENIOR, Grade.parse("senior"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"JUNIOR", "junior", "JuNiOr"})
    void parseEnduresTrickyCases(String text) {
        assertEquals(Grade.JUNIOR, Grade.parse(text));
    }

    @Test
    void parseThrowsExceptionForUnknownGrade() {
        assertThrows(IllegalArgumentException.class, () -> {
            Grade.parse("seniorPlusUltraButActuallyMiddle");
        });
    }
}


