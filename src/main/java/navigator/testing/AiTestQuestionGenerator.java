package navigator.testing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import navigator.common.Grade;
import navigator.gigachat.GigaChatClient;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Генерация и валидация тестовых вопросов через GigaChat.
 */
public class AiTestQuestionGenerator {

    private static final int MAX_ATTEMPTS_PER_LEVEL = 3;

    private final GigaChatClient gigaChatClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AiTestQuestionGenerator(GigaChatClient gigaChatClient) {
        this.gigaChatClient = gigaChatClient;
    }

    public List<TestQuestion> generate(
            long skillId,
            String skillName,
            String roleName,
            Grade grade,
            Map<Integer, Integer> neededPerLevel,
            List<String> existingQuestions
    ) throws InterruptedException {
        Map<Integer, Integer> remaining = new LinkedHashMap<>();
        for (Map.Entry<Integer, Integer> entry : neededPerLevel.entrySet()) {
            if (entry.getValue() != null && entry.getValue() > 0) {
                remaining.put(entry.getKey(), entry.getValue());
            }
        }
        if (remaining.isEmpty()) {
            return List.of();
        }

        Set<String> seenQuestions = new HashSet<>();
        List<String> knownTexts = new ArrayList<>();
        if (existingQuestions != null) {
            for (String text : existingQuestions) {
                if (text != null && !text.isBlank()) {
                    seenQuestions.add(normalize(text));
                    knownTexts.add(text);
                }
            }
        }

        List<TestQuestion> accepted = new ArrayList<>();

        for (Map.Entry<Integer, Integer> entry : remaining.entrySet()) {
            int targetLevel = entry.getKey();
            int stillNeeded = entry.getValue();
            String lastError = null;

            for (int attempt = 1; attempt <= MAX_ATTEMPTS_PER_LEVEL && stillNeeded > 0; attempt++) {
                try {
                    String raw = gigaChatClient.generateTestQuestions(
                            skillName,
                            roleName,
                            grade,
                            Map.of(targetLevel, stillNeeded),
                            knownTexts
                    );
                    List<TestQuestion> batch = parseAndValidate(
                            skillId, skillName, raw, targetLevel, stillNeeded, seenQuestions
                    );
                    if (batch.isEmpty()) {
                        lastError = "ответ не прошёл валидацию JSON";
                    }
                    for (TestQuestion q : batch) {
                        accepted.add(q);
                        knownTexts.add(q.question());
                        stillNeeded--;
                    }
                } catch (IOException | RuntimeException e) {
                    lastError = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                }
            }

            if (stillNeeded > 0 && lastError != null) {
                System.err.println("Ошибка генерации вопросов GigaChat (уровень "
                        + targetLevel + "): " + lastError);
            }
        }

        return accepted;
    }

    private List<TestQuestion> parseAndValidate(
            long skillId,
            String skillName,
            String rawResponse,
            int expectedLevel,
            int limit,
            Set<String> seenQuestions
    ) throws IOException {
        JsonNode root = readJsonLenient(extractJson(rawResponse));
        List<JsonNode> items = new ArrayList<>();

        if (root.isArray()) {
            root.forEach(items::add);
        } else if (root.isObject() && root.path("questions").isArray()) {
            root.path("questions").forEach(items::add);
        } else if (root.isObject() && root.has("question")) {
            items.add(root);
        } else {
            throw new IOException("Ответ GigaChat не является JSON-массивом вопросов");
        }

        List<TestQuestion> valid = new ArrayList<>();

        for (JsonNode node : items) {
            if (valid.size() >= limit) {
                break;
            }
            if (!node.isObject()) {
                continue;
            }

            String question = node.path("question").asText("").trim();
            if (question.isEmpty()) {
                continue;
            }
            String normalizedQuestion = normalize(question);
            if (seenQuestions.contains(normalizedQuestion)) {
                continue;
            }

            JsonNode optionsNode = node.path("options");
            if (!optionsNode.isArray() || optionsNode.size() != 4) {
                continue;
            }

            List<String> options = new ArrayList<>(4);
            Set<String> uniqueOptions = new HashSet<>();
            boolean optionsValid = true;
            for (JsonNode optNode : optionsNode) {
                String opt = optNode.asText("").trim();
                if (opt.isEmpty() || !uniqueOptions.add(normalize(opt))) {
                    optionsValid = false;
                    break;
                }
                options.add(opt);
            }
            if (!optionsValid) {
                continue;
            }

            Integer correctIndex = readInt(node, "correct_index", "correctIndex", "answer_index");
            if (correctIndex == null || correctIndex < 0 || correctIndex > 3) {
                continue;
            }

            String explanation = node.path("explanation").asText("").trim();
            if (explanation.isEmpty()) {
                explanation = "Правильный ответ: " + options.get(correctIndex);
            }

            String topic = node.path("topic").asText("").trim();
            if (topic.isEmpty()) {
                topic = skillName;
            }

            seenQuestions.add(normalizedQuestion);
            valid.add(new TestQuestion(
                    0, skillId, expectedLevel, question, options, correctIndex, explanation, topic, "ai"
            ));
        }

        return valid;
    }

    private JsonNode readJsonLenient(String json) throws IOException {
        try {
            return objectMapper.readTree(json);
        } catch (IOException first) {
            int end = json.lastIndexOf('}');
            while (end > 0) {
                String prefix = json.substring(0, end + 1);
                for (String suffix : new String[]{"]", "]}"}) {
                    try {
                        return objectMapper.readTree(prefix + suffix);
                    } catch (IOException ignored) {
                    }
                }
                end = json.lastIndexOf('}', end - 1);
            }
            throw first;
        }
    }

    private static Integer readInt(JsonNode node, String... keys) {
        for (String key : keys) {
            JsonNode v = node.path(key);
            if (v.isMissingNode() || v.isNull()) {
                continue;
            }
            if (v.isIntegralNumber()) {
                return v.asInt();
            }
            if (v.isTextual()) {
                try {
                    return Integer.parseInt(v.asText().trim());
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return null;
    }

    private static String extractJson(String response) throws IOException {
        if (response == null || response.isBlank()) {
            throw new IOException("Пустой ответ от GigaChat");
        }
        String cleaned = response.trim();
        if (cleaned.startsWith("```json")) {
            cleaned = cleaned.substring(7);
        } else if (cleaned.startsWith("```")) {
            cleaned = cleaned.substring(3);
        }
        if (cleaned.endsWith("```")) {
            cleaned = cleaned.substring(0, cleaned.length() - 3);
        }
        cleaned = cleaned.trim();

        int arrStart = cleaned.indexOf('[');
        int arrEnd = cleaned.lastIndexOf(']');
        int objStart = cleaned.indexOf('{');
        int objEnd = cleaned.lastIndexOf('}');

        if (arrStart >= 0 && (objStart < 0 || arrStart < objStart)) {
            return (arrEnd > arrStart && arrEnd > objEnd)
                    ? cleaned.substring(arrStart, arrEnd + 1)
                    : cleaned.substring(arrStart);
        }
        if (objStart >= 0) {
            return objEnd > objStart ? cleaned.substring(objStart, objEnd + 1) : cleaned.substring(objStart);
        }
        throw new IOException("Ответ GigaChat не содержит JSON");
    }

    private static String normalize(String text) {
        return text.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}
