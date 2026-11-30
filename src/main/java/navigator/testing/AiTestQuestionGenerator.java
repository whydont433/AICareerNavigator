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
 * Генерация и строгая валидация тестовых вопросов через GigaChat.
 * По ТЗ: одна повторная попытка при ошибке или нехватке валидных записей.
 */
public class AiTestQuestionGenerator {

    private static final int MAX_ATTEMPTS = 2;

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

        for (int attempt = 1; attempt <= MAX_ATTEMPTS && !remaining.isEmpty(); attempt++) {
            try {
                String raw = gigaChatClient.generateTestQuestions(
                        skillName, roleName, grade, remaining, knownTexts
                );
                List<TestQuestion> batch = parseAndValidate(skillId, raw, remaining, seenQuestions);
                for (TestQuestion q : batch) {
                    accepted.add(q);
                    knownTexts.add(q.question());
                    int left = remaining.getOrDefault(q.level(), 0) - 1;
                    if (left <= 0) {
                        remaining.remove(q.level());
                    } else {
                        remaining.put(q.level(), left);
                    }
                }
            } catch (IOException | RuntimeException ignored) {
                // По ТЗ при ошибке делаем ровно одну повторную попытку, затем запасной сценарий.
            }
        }

        return accepted;
    }

    List<TestQuestion> parseAndValidate(
            long skillId,
            String rawResponse,
            Map<Integer, Integer> remaining,
            Set<String> seenQuestions
    ) throws IOException {
        String json = extractJson(rawResponse);
        JsonNode root = objectMapper.readTree(json);

        JsonNode array = root;
        if (root.isObject() && root.has("questions") && root.path("questions").isArray()) {
            array = root.path("questions");
        }
        if (!array.isArray()) {
            throw new IOException("Ответ GigaChat не является JSON-массивом");
        }

        Map<Integer, Integer> quota = new LinkedHashMap<>(remaining);
        List<TestQuestion> valid = new ArrayList<>();

        for (JsonNode node : array) {
            if (!node.isObject()) {
                continue;
            }
            if (!node.path("level").isInt()) {
                continue;
            }
            int level = node.path("level").asInt();
            int allowed = quota.getOrDefault(level, 0);
            if (allowed <= 0) {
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

            if (!node.path("correct_index").isInt()) {
                continue;
            }
            int correctIndex = node.path("correct_index").asInt();
            if (correctIndex < 0 || correctIndex > 3) {
                continue;
            }

            String explanation = node.path("explanation").asText("").trim();
            String topic = node.path("topic").asText("").trim();
            if (explanation.isEmpty() || topic.isEmpty()) {
                continue;
            }

            seenQuestions.add(normalizedQuestion);
            quota.put(level, allowed - 1);
            valid.add(new TestQuestion(
                    0, skillId, level, question, options, correctIndex, explanation, topic, "ai"
            ));
        }

        return valid;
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

        if (arrStart >= 0 && arrEnd > arrStart && (objStart < 0 || arrStart < objStart)) {
            return cleaned.substring(arrStart, arrEnd + 1);
        }
        if (objStart >= 0 && objEnd > objStart) {
            return cleaned.substring(objStart, objEnd + 1);
        }
        throw new IOException("Ответ GigaChat не содержит JSON");
    }

    private static String normalize(String text) {
        return text.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}
