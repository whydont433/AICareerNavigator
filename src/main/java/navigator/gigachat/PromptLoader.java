package navigator.gigachat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public final class PromptLoader {

    private PromptLoader() {
    }

    public static String load(String fileName) {
        String path = "/prompts/" + fileName;
        try (InputStream in = PromptLoader.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Не найден файл промпта: " + path);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось прочитать промпт: " + path, e);
        }
    }
}
