package navigator.gigachat;

import navigator.config.EnvConfig;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import navigator.common.Grade;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class GigaChatClient {

    private static final String AUTH_URL =
            "https://ngw.devices.sberbank.ru:9443/api/v2/oauth";

    private static final String CHAT_URL =
            "https://gigachat.devices.sberbank.ru/api/v1/chat/completions";

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    private String authKey;
    private final String scope;
    private final String model;

    private String accessToken;
    private Instant tokenExpiresAt;

    public GigaChatClient() {
        this.scope = getEnv("GIGACHAT_SCOPE", "GIGACHAT_API_PERS");
        this.model = getEnv("GIGACHAT_MODEL", "GigaChat");
        this.httpClient = buildHttpClient();
        this.objectMapper = new ObjectMapper();
    }

    private static HttpClient buildHttpClient() {
        if ("true".equalsIgnoreCase(EnvConfig.get("GIGACHAT_INSECURE_SSL"))) {
            try {
                TrustManager[] trustAll = new TrustManager[]{
                        new X509TrustManager() {
                            @Override
                            public X509Certificate[] getAcceptedIssuers() {
                                return new X509Certificate[0];
                            }

                            @Override
                            public void checkClientTrusted(X509Certificate[] certs, String authType) {
                            }

                            @Override
                            public void checkServerTrusted(X509Certificate[] certs, String authType) {
                            }
                        }
                };
                SSLContext sslContext = SSLContext.getInstance("TLS");
                sslContext.init(null, trustAll, new SecureRandom());
                return HttpClient.newBuilder()
                        .sslContext(sslContext)
                        .build();
            } catch (GeneralSecurityException e) {
                throw new IllegalStateException("Не удалось настроить SSLContext для GigaChat", e);
            }
        }
        return HttpClient.newHttpClient();
    }

    private static String requireEnv(String name) {
        String value = EnvConfig.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Не задана переменная окружения " + name);
        }
        return value;
    }

    private static String getEnv(String name, String defaultValue) {
        String value = EnvConfig.get(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    private synchronized String getAccessToken() throws IOException, InterruptedException {
        if (accessToken != null
                && tokenExpiresAt != null
                && Instant.now().isBefore(tokenExpiresAt)) {
            return accessToken;
        }

        if (authKey == null) {
            authKey = requireEnv("GIGACHAT_AUTH_KEY");
        }

        String form = "scope=" + URLEncoder.encode(scope, StandardCharsets.UTF_8);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(AUTH_URL))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Accept", "application/json")
                .header("RqUID", UUID.randomUUID().toString())
                .header("Authorization", "Basic " + authKey)
                .timeout(Duration.ofSeconds(30))
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();

        HttpResponse<String> response = sendWithRetry(request);

        if (response.statusCode() != 200) {
            throw new IOException(
                    "Ошибка авторизации GigaChat: HTTP "
                            + response.statusCode()
                            + ", ответ: " + response.body()
            );
        }

        JsonNode json = objectMapper.readTree(response.body());
        accessToken = json.path("access_token").asText(null);
        long expiresAt = json.path("expires_at").asLong(0);

        if (accessToken == null || expiresAt == 0) {
            throw new IOException("Некорректный ответ OAuth GigaChat");
        }

        tokenExpiresAt = Instant.ofEpochMilli(expiresAt).minusSeconds(60);
        return accessToken;
    }

    private HttpResponse<String> sendWithRetry(HttpRequest request)
            throws IOException, InterruptedException {
        final int maxAttempts = 3;
        HttpResponse<String> response = null;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();

            if (status != 429 && status < 500) {
                return response;
            }

            if (attempt < maxAttempts) {
                Thread.sleep(2000L * attempt);
            }
        }

        return response;
    }

    /**
     * Общий метод отправки запроса в GigaChat (единый LLM-клиент для модулей 4.1, 4.2, 4.4, 4.5).
     */
    public String chat(String systemPrompt, String userPrompt, double temperature, int maxTokens)
            throws IOException, InterruptedException {
        String token = getAccessToken();

        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", model);
        body.put("temperature", temperature);
        if (maxTokens > 0) {
            body.put("max_tokens", maxTokens);
        }

        ArrayNode messages = body.putArray("messages");

        ObjectNode systemMessage = messages.addObject();
        systemMessage.put("role", "system");
        systemMessage.put("content", systemPrompt);

        ObjectNode userMessage = messages.addObject();
        userMessage.put("role", "user");
        userMessage.put("content", userPrompt);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(CHAT_URL))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(120))
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();

        HttpResponse<String> response = sendWithRetry(request);

        if (response.statusCode() != 200) {
            throw new IOException(
                    "Ошибка GigaChat API: HTTP "
                            + response.statusCode()
                            + ", ответ: " + response.body()
            );
        }

        JsonNode content = objectMapper.readTree(response.body())
                .path("choices")
                .path(0)
                .path("message")
                .path("content");

        if (content.isMissingNode() || content.isNull()) {
            throw new IOException("GigaChat не вернул содержимое ответа");
        }

        return content.asText();
    }

    public String groupSkillSynonyms(List<String> skillNames)
            throws IOException, InterruptedException {
        if (skillNames == null || skillNames.isEmpty()) {
            throw new IllegalArgumentException("Список навыков пуст");
        }
        String systemPrompt = PromptLoader.load("skill_synonym_grouping.txt");
        String userPrompt = "Список навыков:\n" + String.join("\n", skillNames);
        return chat(systemPrompt, userPrompt, 0.0, 3000);
    }

    public String extractSkills(String description)
            throws IOException, InterruptedException {
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Описание вакансии пустое");
        }
        String systemPrompt = PromptLoader.load("vacancy_skill_extraction.txt");
        String userPrompt = "Проанализируй вакансию и извлеки навыки:\n\n" + description;
        return chat(systemPrompt, userPrompt, 0.1, 2500);
    }

    public String extractUserSkills(String userBio, String skillsCatalog)
            throws IOException, InterruptedException {
        if (userBio == null || userBio.isBlank()) {
            throw new IllegalArgumentException("Текст о себе пуст");
        }
        String systemPrompt = PromptLoader.load("user_skill_extraction.txt");
        String userPrompt = """
                <skills_catalog>
                %s
                </skills_catalog>

                <user_text>
                %s
                </user_text>
                """.formatted(skillsCatalog, userBio);
        return chat(systemPrompt, userPrompt, 0.0, 2500);
    }

    public String generateTestQuestions(
            String skillName,
            String roleName,
            Grade grade,
            Map<Integer, Integer> neededPerLevel,
            List<String> existingQuestions
    ) throws IOException, InterruptedException {
        if (skillName == null || skillName.isBlank()) {
            throw new IllegalArgumentException("Не указан навык для генерации теста");
        }
        if (neededPerLevel == null || neededPerLevel.isEmpty()) {
            throw new IllegalArgumentException("Не указаны уровни для генерации теста");
        }

        StringBuilder levelsText = new StringBuilder();
        neededPerLevel.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> levelsText
                        .append("- Уровень ")
                        .append(entry.getKey())
                        .append(": ")
                        .append(entry.getValue())
                        .append(" шт.\n"));

        String existingText;
        if (existingQuestions == null || existingQuestions.isEmpty()) {
            existingText = "Нет существующих вопросов.";
        } else {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < existingQuestions.size(); i++) {
                sb.append(i + 1).append(". ").append(existingQuestions.get(i)).append('\n');
            }
            existingText = sb.toString();
        }

        String systemPrompt = PromptLoader.load("test_generation.txt");
        String userPrompt = """
                <context>
                Навык: %s
                Целевая роль: %s
                Грейд: %s
                </context>

                <requested_levels>
                %s</requested_levels>

                <existing_questions>
                %s</existing_questions>

                Сгенерируй ровно запрошенное количество новых вопросов и верни строго JSON-массив.
                """.formatted(
                skillName,
                roleName == null ? "IT-специалист" : roleName,
                grade == null ? "MIDDLE" : grade.name(),
                levelsText,
                existingText
        );

        return chat(systemPrompt, userPrompt, 0.3, 4000);
    }
}
