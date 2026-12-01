package navigator.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public final class EnvConfig {
    private static final Map<String, String> DOT_ENV = load();

    private EnvConfig() {}

    public static String get(String name) {
        String sys = System.getenv(name);
        if (sys != null && !sys.isBlank()) return sys.trim();
        String val = DOT_ENV.get(name);
        return (val == null || val.isBlank()) ? null : val;
    }

    private static Map<String, String> load() {
        Path path = Path.of(".env");
        if (!Files.isRegularFile(path)) return Collections.emptyMap();
        Map<String, String> map = new HashMap<>();
        try {
            for (String raw : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                String line = raw.replace("\uFEFF", "").trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                int eq = line.indexOf('=');
                if (eq <= 0) continue;
                String k = line.substring(0, eq).trim();
                String v = line.substring(eq + 1).trim();
                if (v.endsWith(";")) v = v.substring(0, v.length() - 1).trim();
                if ((v.startsWith("\"") && v.endsWith("\"")) || (v.startsWith("'") && v.endsWith("'"))) {
                    v = v.substring(1, v.length() - 1);
                }
                if (!k.isEmpty()) map.put(k, v);
            }
        } catch (IOException ignored) {}
        return Collections.unmodifiableMap(map);
    }
}
