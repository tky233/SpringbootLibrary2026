package com.example.library.ai;

import com.example.library.config.AiProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 图书自动分类与打标签（作业四 · 功能二）
 *
 * 流程：
 *  1. 本地规则引擎先给出「类型 + 标签 + 书架位置 + 置信度」作为基线，
 *     保证没有网络 / 没有密钥时该功能依然可用；
 *  2. 大模型可用时，用严格 JSON 提示词让它给出更贴近语义的分类与标签，
 *     并做二次校验（类型必须在馆藏既有类型中、标签数量与长度合法），
 *     校验不通过则自动回退规则结果，避免把「不属于本馆分类体系」的答案写进数据库。
 */
@Service
public class BookClassifyService {

    private static final Logger log = LoggerFactory.getLogger(BookClassifyService.class);
    private static final int MAX_TAG_LENGTH = 12;

    private final AiClient aiClient;
    private final AiProperties properties;
    private final ObjectMapper objectMapper;

    public BookClassifyService(AiClient aiClient, AiProperties properties, ObjectMapper objectMapper) {
        this.aiClient = aiClient;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    /** 分类请求 */
    public record ClassifyCommand(String title, String author, String publisher, String introduction) {
    }

    /**
     * 生成分类与标签
     *
     * @param command 图书基本信息
     * @param existingTypes 馆藏中已有的类型（大模型输出必须落在该集合内）
     */
    public Map<String, Object> classify(ClassifyCommand command, List<String> existingTypes) {
        String text = join(command.title(), command.author(), command.publisher(), command.introduction());
        List<String> allowedTypes = allowedTypes(existingTypes);

        Map<String, Object> ruleResult = ruleClassify(text, allowedTypes);
        Map<String, Object> result = new LinkedHashMap<>(ruleResult);

        if (aiClient.remoteReady() && !text.isBlank()) {
            Optional<Map<String, Object>> llmResult = llmClassify(command, text, allowedTypes);
            if (llmResult.isPresent()) {
                Map<String, Object> merged = new LinkedHashMap<>(llmResult.get());
                // 大模型给出的类型不在馆藏类型中时，保留规则结果的类型与书架位置
                Object llmType = merged.get("type");
                if (llmType == null || !allowedTypes.contains(String.valueOf(llmType))) {
                    merged.put("type", ruleResult.get("type"));
                    merged.put("typeAdjusted", true);
                }
                merged.put("location", LibraryTaxonomy.shelfOf(String.valueOf(merged.get("type"))));
                merged.put("source", "大模型（" + properties.getChatModel() + "）");
                merged.put("usedAi", true);
                merged.put("mode", aiClient.modeLabel());
                result = merged;
            }
        }
        result.putIfAbsent("source", "本地规则引擎");
        result.putIfAbsent("usedAi", false);
        result.put("mode", aiClient.modeLabel());

        Object tags = result.get("tags");
        List<String> tagList = tags instanceof List<?> list
                ? list.stream().map(String::valueOf).filter(tag -> !tag.isBlank()).toList()
                : List.of();
        // 位置最终以「类型 + 标签」推导，保证与《图书馆管理规则》第七节的书架分区一致
        result.put("location", LibraryTaxonomy.shelfOf(String.valueOf(result.get("type")),
                String.join(" ", tagList)));
        result.put("tags", tagList);
        result.put("tagsText", String.join(" ", tagList));
        return result;
    }

    /** 规则分类：本地基线 */
    private Map<String, Object> ruleClassify(String text, List<String> allowedTypes) {
        Map<String, Double> scores = LibraryTaxonomy.typeScores(text);
        String type = scores.entrySet().stream()
                .filter(entry -> allowedTypes.contains(entry.getKey()))
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElseGet(() -> LibraryTaxonomy.bestType(text));
        if (type == null || !allowedTypes.contains(type)) {
            type = allowedTypes.isEmpty() ? "综合" : allowedTypes.get(0);
        }
        List<String> tags = LibraryTaxonomy.tagsOf(text, type, 5);
        double confidence = scores.getOrDefault(type, 0.55D);
        confidence = Math.min(0.92D, Math.max(0.55D, 0.55D + 0.35D * (confidence - 0.4D)));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("type", type);
        result.put("tags", tags);
        result.put("confidence", Math.round(confidence * 100D) / 100D);
        result.put("location", LibraryTaxonomy.shelfOf(type, String.join(" ", tags)));
        result.put("summary", summaryOf(text));
        result.put("reason", "依据书名、作者、出版社与简介中的关键词匹配馆藏分类体系（"
                + String.join("、", LibraryTaxonomy.knownTypes()) + "）");
        result.put("source", "本地规则引擎");
        result.put("usedAi", false);
        return result;
    }

    /** 大模型分类 */
    private Optional<Map<String, Object>> llmClassify(ClassifyCommand command, String text, List<String> allowedTypes) {
        String system = "你是图书馆的图书编目助手，只负责给图书定分类和标签。"
                + "必须严格按指定 JSON 格式输出，不得输出任何解释性文字。";
        StringBuilder user = new StringBuilder();
        user.append("请为下面这本图书指定分类和标签。\n");
        user.append("书名：").append(nvl(command.title())).append('\n');
        user.append("作者：").append(nvl(command.author())).append('\n');
        user.append("出版社：").append(nvl(command.publisher())).append('\n');
        user.append("简介：").append(nvl(command.introduction())).append('\n');
        user.append("可选分类（只能选其中一个）：").append(String.join("、", allowedTypes)).append('\n');
        user.append("要求：\n");
        user.append("1）输出 3~5 个标签，每个标签 2~6 个字，体现内容主题与阅读难度（如 入门、进阶、算法、实战、经典）；\n");
        user.append("2）summary 为 20 字以内的选书推荐语；reason 为 30 字以内的判断依据；confidence 为 0~1 的小数；\n");
        user.append("3）只输出 JSON，格式：{\"type\":\"分类\",\"tags\":[\"标签1\",\"标签2\"],"
                + "\"summary\":\"推荐语\",\"reason\":\"依据\",\"confidence\":0.9}\n");
        Optional<String> response = aiClient.chat(system, user.toString(), 0.1);
        if (response.isEmpty()) {
            return Optional.empty();
        }
        String json = extractJson(response.get());
        if (json == null) {
            return Optional.empty();
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            String type = node.path("type").asText("").trim();
            if (type.isEmpty()) {
                return Optional.empty();
            }
            Set<String> tags = new LinkedHashSet<>();
            for (JsonNode tag : node.path("tags")) {
                String value = tag.asText("").trim().replaceAll("[\\s,，]", "");
                if (!value.isEmpty() && value.length() <= MAX_TAG_LENGTH) {
                    tags.add(value);
                }
                if (tags.size() >= 6) {
                    break;
                }
            }
            if (tags.isEmpty()) {
                return Optional.empty();
            }
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("type", type);
            result.put("tags", new ArrayList<>(tags));
            result.put("summary", node.path("summary").asText("").trim());
            result.put("reason", node.path("reason").asText("").trim());
            double confidence = node.path("confidence").asDouble(0.8D);
            result.put("confidence", Math.round(Math.max(0.3D, Math.min(0.99D, confidence)) * 100D) / 100D);
            return Optional.of(result);
        } catch (Exception e) {
            log.warn("解析大模型分类结果失败，回退到规则引擎：{}", e.getMessage());
            return Optional.empty();
        }
    }

    /** 从模型输出中截取第一段 JSON */
    private String extractJson(String text) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return null;
        }
        return text.substring(start, end + 1);
    }

    /** 允许的类型集合：优先使用数据库中已有的类型，保证分类结果与馆藏一致 */
    private List<String> allowedTypes(List<String> existingTypes) {
        List<String> types = new ArrayList<>();
        if (existingTypes != null) {
            for (String type : existingTypes) {
                if (type != null && !type.isBlank() && !types.contains(type.trim())) {
                    types.add(type.trim());
                }
            }
        }
        if (types.isEmpty()) {
            types.addAll(LibraryTaxonomy.knownTypes());
        }
        return types;
    }

    private String summaryOf(String text) {
        String normalized = text.replaceAll("\\s+", " ").trim();
        return normalized.length() <= 20 ? normalized : normalized.substring(0, 20) + "…";
    }

    private String join(String... parts) {
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (part != null && !part.isBlank()) {
                builder.append(part.trim()).append(' ');
            }
        }
        return builder.toString().trim();
    }

    private String nvl(String text) {
        return text == null ? "" : text.trim();
    }
}