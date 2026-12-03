package com.example.library.ai;

import com.example.library.config.AiProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 大模型调用客户端（OpenAI 兼容协议）
 *
 * 设计原则：
 * 1. 调用失败绝不抛异常，统一返回 Optional.empty()，由上层自动降级为本地语义引擎；
 * 2. 内置熔断：连续失败 3 次后暂停远程调用 60 秒，避免每个请求都等到超时；
 * 3. 只依赖 JDK HttpClient + Jackson，不引入任何额外 SDK，方便打包与离线演示。
 */
@Component
public class AiClient {

    private static final Logger log = LoggerFactory.getLogger(AiClient.class);

    private final AiProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private volatile long pauseUntil = 0L;
    private volatile String lastError = "";

    public AiClient(AiProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.max(3, properties.getConnectTimeoutSeconds())))
                .build();
    }

    /** 是否配置了可用的远程模型 */
    public boolean remoteEnabled() {
        return properties.isRemoteEnabled();
    }

    /** 当前是否真的可以走远程（未熔断） */
    public boolean remoteReady() {
        return remoteEnabled() && System.currentTimeMillis() >= pauseUntil;
    }

    /** 当前运行模式，用于前端展示 */
    public String modeLabel() {
        if (!properties.isEnabled()) {
            return "本地语义引擎";
        }
        if (!remoteEnabled()) {
            return "本地语义引擎（未配置 API Key）";
        }
        return remoteReady()
                ? "大模型在线（" + properties.getChatModel() + "）"
                : "本地语义引擎（大模型暂时不可用，已熔断 60 秒）";
    }

    public String getLastError() {
        return lastError;
    }

    /** 对话补全 */
    public Optional<String> chat(String systemPrompt, String userPrompt) {
        return chat(systemPrompt, userPrompt, properties.getTemperature());
    }

    public Optional<String> chat(String systemPrompt, String userPrompt, double temperature) {
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("model", properties.getChatModel());
        payload.put("temperature", Math.max(0D, Math.min(1.5D, temperature)));
        ArrayNode messages = payload.putArray("messages");
        ObjectNode system = messages.addObject();
        system.put("role", "system");
        system.put("content", systemPrompt == null ? "" : systemPrompt);
        ObjectNode user = messages.addObject();
        user.put("role", "user");
        user.put("content", userPrompt == null ? "" : userPrompt);

        Optional<JsonNode> response = post("/chat/completions", payload);
        if (response.isEmpty()) {
            return Optional.empty();
        }
        JsonNode content = response.get().path("choices").path(0).path("message").path("content");
        if (content.isMissingNode() || content.isNull()) {
            return Optional.empty();
        }
        String text = content.asText("").trim();
        return text.isEmpty() ? Optional.empty() : Optional.of(text);
    }

    /** 文本向量化 */
    public Optional<double[]> embed(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        if (properties.isSendDimensions() && properties.getEmbeddingDim() > 0) {
            Optional<double[]> withDim = requestEmbedding(text, properties.getEmbeddingDim());
            if (withDim.isPresent()) {
                return withDim;
            }
        }
        return requestEmbedding(text, 0);
    }

    private Optional<double[]> requestEmbedding(String text, int dimensions) {
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("model", properties.getEmbeddingModel());
        payload.put("input", text.length() > 2000 ? text.substring(0, 2000) : text);
        if (dimensions > 0) {
            payload.put("dimensions", dimensions);
        }
        Optional<JsonNode> response = post("/embeddings", payload);
        if (response.isEmpty()) {
            return Optional.empty();
        }
        JsonNode array = response.get().path("data").path(0).path("embedding");
        if (!array.isArray() || array.isEmpty()) {
            return Optional.empty();
        }
        double[] vector = new double[array.size()];
        for (int i = 0; i < array.size(); i++) {
            vector[i] = array.get(i).asDouble();
        }
        return Optional.of(vector);
    }

    private Optional<JsonNode> post(String path, ObjectNode payload) {
        if (!remoteReady()) {
            return Optional.empty();
        }
        try {
            String body = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(properties.trimmedBaseUrl() + path))
                    .timeout(Duration.ofSeconds(Math.max(5, properties.getReadTimeoutSeconds())))
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .header("Authorization", "Bearer " + properties.getApiKey().trim())
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() / 100 != 2) {
                throw new IllegalStateException("HTTP " + response.statusCode() + " " + abbreviate(response.body()));
            }
            consecutiveFailures.set(0);
            return Optional.of(objectMapper.readTree(response.body()));
        } catch (Exception e) {
            lastError = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            int failures = consecutiveFailures.incrementAndGet();
            if (failures >= 3) {
                pauseUntil = System.currentTimeMillis() + 60_000L;
                consecutiveFailures.set(0);
                log.warn("大模型接口连续失败 {} 次，暂停远程调用 60 秒，期间使用本地语义引擎：{}", failures, lastError);
            } else {
                log.warn("调用大模型接口失败（第 {} 次），本次自动降级为本地语义引擎：{}", failures, lastError);
            }
            return Optional.empty();
        }
    }

    private String abbreviate(String text) {
        if (text == null) {
            return "";
        }
        String oneLine = text.replaceAll("\\s+", " ");
        return oneLine.length() > 300 ? oneLine.substring(0, 300) + "..." : oneLine;
    }
}