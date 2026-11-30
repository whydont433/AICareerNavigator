package navigator.testing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class QuestionBankLoader {

    private static final String RESOURCE_PATH = "/tests/bank_questions.json";
    private final Map<String, List<TestQuestion>> bySkill = new HashMap<>();

    public QuestionBankLoader() {
        load();
    }

    private void load() {
        try (InputStream in = QuestionBankLoader.class.getResourceAsStream(RESOURCE_PATH)) {
            if (in == null) {
                return;
            }
            ObjectMapper mapper = new ObjectMapper();
            JsonNode root = mapper.readTree(in);
            if (!root.isArray()) {
                return;
            }
            for (JsonNode node : root) {
                String skill = normalizeKey(node.path("skill").asText(""));
                int level = node.path("level").asInt(-1);
                String question = node.path("question").asText("").trim();
                int correctIndex = node.path("correct_index").asInt(-1);
                String explanation = node.path("explanation").asText("").trim();
                String topic = node.path("topic").asText("").trim();

                List<String> options = new ArrayList<>();
                JsonNode opts = node.path("options");
                if (opts.isArray()) {
                    for (JsonNode opt : opts) {
                        options.add(opt.asText("").trim());
                    }
                }

                if (skill.isEmpty() || level < 1 || level > 6 || question.isEmpty()
                        || options.size() != 4 || correctIndex < 0 || correctIndex > 3
                        || explanation.isEmpty() || topic.isEmpty()) {
                    continue;
                }

                bySkill.computeIfAbsent(skill, k -> new ArrayList<>())
                        .add(new TestQuestion(0, 0, level, question, options, correctIndex, explanation, topic, "bank"));
            }
        } catch (IOException ignored) {
        }
    }

    public void seedIfNeeded(long skillId, String skillName, TestRepository repository) {
        String key = normalizeKey(skillName);
        List<TestQuestion> questions = bySkill.get(key);
        if (questions == null && key.contains("java") && !key.contains("javascript")) {
            questions = bySkill.get("java");
        } else if (questions == null && (key.equals("postgresql") || key.equals("postgres"))) {
            questions = bySkill.get("sql");
        }
        if (questions != null && !questions.isEmpty()) {
            repository.saveBankQuestionsIfAbsent(skillId, questions);
        }
    }

    private static String normalizeKey(String text) {
        return text == null ? "" : text.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}
