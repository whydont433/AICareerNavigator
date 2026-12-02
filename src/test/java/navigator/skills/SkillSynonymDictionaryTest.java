package navigator.skills;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SkillSynonymDictionaryTest {

    private SkillSynonymDictionary dictionary;

    @BeforeEach
    void setUp() {
        dictionary = new SkillSynonymDictionary();
    }

    @Test
    void resolveHardcodedSynonyms() {

        assertEquals("javascript", dictionary.resolve("js"));
        assertEquals("javascript", dictionary.resolve("java script"));
        assertEquals("postgresql", dictionary.resolve("postgres"));
        assertEquals("kubernetes", dictionary.resolve("k8s"));
    }

    @Test
    void returnSameButParsedStringIfNoSynonym() {
        // Если синонима нет, тогда должен вернуться нижнем регистре и без лишних пробелов
        assertEquals("some kind of unknown skill", dictionary.resolve("   soMe kiND of unkNown     SKILL "));
    }

    @Test
    void learnNewSynonym() {
        assertEquals("джава", dictionary.resolve("джава"));
        // обучение
        dictionary.learn("джава", "java");
        // научился. должен уметь
        assertEquals("java", dictionary.resolve("джава"));
    }

    @Test
    void resolveChainOfSynonyms() {
        // учим цепочку: "node" в "node.js" в "javascript"
        dictionary.learn("node", "node.js");
        dictionary.learn("node.js", "javascript");

        assertEquals("javascript", dictionary.resolve("node"));
    }

    @Test
    void shouldNotLoopInfinitelyOnCyclicSynonyms() {
        // цикл: "a" идет в "b", "b" идет в "a"
        dictionary.learn("a", "b");
        dictionary.learn("b", "a");

        // метод должен не зависнуть, а вернуть одно из значений
        String result = dictionary.resolve("a");
        assertNotNull(result);
        assertTrue(result.equals("a") || result.equals("b"));
    }

    @Test
    void throwExceptionForNullOrBlankInput() {
        assertThrows(IllegalArgumentException.class, () -> dictionary.resolve(null));
        assertThrows(IllegalArgumentException.class, () -> dictionary.resolve("   "));
    }

    @Test
    void ignoreEmptyLearnArguments() {
        // обучение пустыми строками не должно ломать словарь
        dictionary.learn("", "java");
        dictionary.learn("js", "");

        // Проверяем, что "js" всё еще резолвится в "javascript" (из хардкода)
        assertEquals("javascript", dictionary.resolve("js"));
    }
}