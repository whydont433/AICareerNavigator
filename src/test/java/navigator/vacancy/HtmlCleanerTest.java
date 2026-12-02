package navigator.vacancy;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class HtmlCleanerTest {

    @Test
    void emptyStringForEmptyInput() {
        assertEquals("", HtmlCleaner.clean(""));
    }

    @Test
    void shouldReturnEmptyStringEnduringNull() {
        assertEquals("", HtmlCleaner.clean(null));
    }

    @Test
    void shouldRemoveHtmlTags() {
        assertEquals("Makima is listening", HtmlCleaner.clean("<b>Makima is listening</b>"));
    }

    @Test
    void shouldRemoveTagsAndKeepSeparatedText() {
        assertEquals("Makima is listening", HtmlCleaner.clean("<p>Makima is</p><p>listening</p>"));
    }

}