package com.example.library.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 图书馆管理规则文档（AI 助手唯一的「业务知识」来源）
 *
 * 规则以 JSON 形式维护在 resources/ai/library-rules.json，
 * 启动时拆分为一条条「知识块」写入 knowledge 表并做向量化，
 * 同时原样提供给「图书馆规则」页面展示，保证页面、知识库、说明文档三者内容一致。
 */
@Component
public class LibraryRuleBook {

    private static final Logger log = LoggerFactory.getLogger(LibraryRuleBook.class);
    private static final String RESOURCE = "ai/library-rules.json";

    private final ObjectMapper objectMapper;
    private final List<RuleItem> items = new ArrayList<>();

    private JsonNode document;
    private String name = "校园图书馆管理规则";
    private String version = "2026.1";
    private String notice = "";

    public LibraryRuleBook(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** 一条规则（写入 knowledge 表的一行） */
    public record RuleItem(String sectionKey, String sectionTitle, String sectionIcon,
                           String key, String title, String content, List<String> keywords) {
    }

    @PostConstruct
    public void load() {
        ClassPathResource resource = new ClassPathResource(RESOURCE);
        if (!resource.exists()) {
            log.warn("未找到图书馆规则文件 {}，AI 助手将只能依据图书信息回答", RESOURCE);
            return;
        }
        try (InputStream input = resource.getInputStream()) {
            JsonNode root = objectMapper.readTree(input);
            document = root;
            name = root.path("name").asText(name);
            version = root.path("version").asText(version);
            notice = root.path("notice").asText("");
            for (JsonNode section : root.path("sections")) {
                String sectionKey = section.path("key").asText("");
                String sectionTitle = section.path("title").asText("");
                String sectionIcon = section.path("icon").asText("");
                for (JsonNode item : section.path("items")) {
                    List<String> keywords = new ArrayList<>();
                    for (JsonNode keyword : item.path("keywords")) {
                        String text = keyword.asText("").trim();
                        if (!text.isEmpty()) {
                            keywords.add(text);
                        }
                    }
                    items.add(new RuleItem(sectionKey, sectionTitle, sectionIcon,
                            item.path("key").asText(""), item.path("title").asText(""),
                            item.path("content").asText(""), keywords));
                }
            }
            log.info("图书馆规则文档加载完成：{} v{}，共 {} 条规则", name, version, items.size());
        } catch (Exception e) {
            log.error("加载图书馆规则文件失败，AI 助手将只能依据图书信息回答", e);
        }
    }

    public List<RuleItem> items() {
        return Collections.unmodifiableList(items);
    }

    public JsonNode document() {
        return document;
    }

    public String name() {
        return name;
    }

    public String version() {
        return version;
    }

    public String notice() {
        return notice;
    }

    /** 规则全文（供大模型提示词使用，保证信息完整） */
    public String plainText() {
        StringBuilder builder = new StringBuilder();
        String currentSection = "";
        for (RuleItem item : items) {
            if (!item.sectionTitle().equals(currentSection)) {
                currentSection = item.sectionTitle();
                builder.append('\n').append(currentSection).append('\n');
            }
            builder.append("【").append(item.title()).append("】")
                    .append(item.content()).append('\n');
        }
        return builder.toString().trim();
    }
}