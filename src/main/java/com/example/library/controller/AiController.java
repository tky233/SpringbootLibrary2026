package com.example.library.controller;

import com.example.library.ai.AiClient;
import com.example.library.ai.AssistantService;
import com.example.library.ai.BookClassifyService;
import com.example.library.ai.BookSemanticService;
import com.example.library.ai.KnowledgeService;
import com.example.library.ai.LibraryRuleBook;
import com.example.library.annotation.OpLog;
import com.example.library.annotation.RequirePermission;
import com.example.library.common.Result;
import com.example.library.common.UserContext;
import com.example.library.config.AiProperties;
import com.example.library.dto.AiChatRequest;
import com.example.library.dto.AiClassifyRequest;
import com.example.library.dto.AiFeedbackRequest;
import com.example.library.dto.AiSearchRequest;
import com.example.library.repository.BookRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 大模型（AI）接口：智能搜索、图书自动分类、悬浮 AI 助手
 *
 * 权限说明：智能搜索与助手问答所有登录用户都可以使用；
 * 自动分类需要 book:add / book:edit；索引重建需要 book:edit；统计与日志需要 log:query。
 */
@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final BookSemanticService bookSemanticService;
    private final BookClassifyService bookClassifyService;
    private final AssistantService assistantService;
    private final KnowledgeService knowledgeService;
    private final LibraryRuleBook ruleBook;
    private final AiClient aiClient;
    private final AiProperties aiProperties;
    private final BookRepository bookRepository;

    public AiController(BookSemanticService bookSemanticService,
                        BookClassifyService bookClassifyService,
                        AssistantService assistantService,
                        KnowledgeService knowledgeService,
                        LibraryRuleBook ruleBook,
                        AiClient aiClient,
                        AiProperties aiProperties,
                        BookRepository bookRepository) {
        this.bookSemanticService = bookSemanticService;
        this.bookClassifyService = bookClassifyService;
        this.assistantService = assistantService;
        this.knowledgeService = knowledgeService;
        this.ruleBook = ruleBook;
        this.aiClient = aiClient;
        this.aiProperties = aiProperties;
        this.bookRepository = bookRepository;
    }

    /** 功能一：自然语言智能搜索 */
    @PostMapping("/search")
    @OpLog(module = "AI", operation = "图书智能搜索")
    public Result<Map<String, Object>> search(@RequestBody AiSearchRequest request) {
        BookSemanticService.SearchCommand command = new BookSemanticService.SearchCommand(
                request.getQuery(), request.getPageNum(), request.getPageSize(),
                request.getType(), request.getAvailableOnly(),
                !Boolean.FALSE.equals(request.getWithAnswer()));
        return Result.ok(bookSemanticService.search(command));
    }

    /** 功能二：新增图书时自动分类与打标签 */
    @PostMapping("/classify")
    @RequirePermission({"book:add", "book:edit"})
    @OpLog(module = "AI", operation = "AI自动分类")
    public Result<Map<String, Object>> classify(@RequestBody AiClassifyRequest request) {
        List<String> types = bookRepository.findDistinctTypes();
        Map<String, Object> result = bookClassifyService.classify(
                new BookClassifyService.ClassifyCommand(request.getTitle(), request.getAuthor(),
                        request.getPublisher(), request.getIntroduction()), types);
        return Result.ok("AI 已给出分类与标签建议", result);
    }

    /** 功能三：悬浮 AI 助手对话 */
    @PostMapping("/chat")
    @OpLog(module = "AI", operation = "AI助手问答")
    public Result<Map<String, Object>> chat(@RequestBody AiChatRequest request) {
        return Result.ok(assistantService.chat(request.getSessionId(), request.getMessage(), UserContext.get()));
    }

    /** 会话历史 */
    @GetMapping("/history")
    public Result<List<Map<String, Object>>> history(@RequestParam String sessionId) {
        return Result.ok(assistantService.history(sessionId));
    }

    /** 回答反馈（点赞 / 点踩） */
    @PostMapping("/feedback")
    public Result<Void> feedback(@RequestBody AiFeedbackRequest request) {
        assistantService.feedback(request.getLogId(), request.getFeedback(), request.getNote());
        return Result.ok("感谢反馈，我们会持续优化回答质量", null);
    }

    /** 运行状态：模式（大模型 / 本地）、知识库条数、索引进度 */
    @GetMapping("/status")
    public Result<Map<String, Object>> status() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("mode", aiClient.modeLabel());
        map.put("remoteEnabled", aiClient.remoteEnabled());
        map.put("remoteReady", aiClient.remoteReady());
        map.put("baseUrl", aiProperties.trimmedBaseUrl());
        map.put("chatModel", aiProperties.getChatModel());
        map.put("embeddingModel", aiProperties.getEmbeddingModel());
        map.put("knowledgeCount", knowledgeService.count());
        map.put("rulesName", ruleBook.name());
        map.put("rulesVersion", ruleBook.version());
        map.put("fallbackAnswer", aiProperties.getFallbackAnswer());
        map.put("minKnowledgeScore", aiProperties.getMinKnowledgeScore());
        map.put("index", bookSemanticService.indexStatus());
        map.put("statistics", assistantService.statistics());
        return Result.ok(map);
    }

    /** 图书馆管理规则全文（规则页展示 + 知识库来源） */
    @GetMapping("/rules")
    public Result<JsonNode> rules() {
        JsonNode document = ruleBook.document();
        if (document == null) {
            return Result.error("规则文档尚未加载");
        }
        return Result.ok(document);
    }

    /** 重建全部图书语义索引（换向量模型后使用；操作员与管理员均可执行） */
    @PostMapping("/reindex")
    @RequirePermission({"book:edit", "book:add", "log:query"})
    @OpLog(module = "AI", operation = "重建图书语义索引")
    public Result<Map<String, Object>> reindex() {
        int count = bookSemanticService.reindexAll();
        int knowledge = knowledgeService.reindexAll();
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("books", count);
        map.put("knowledge", knowledge);
        map.put("space", aiProperties.getEmbeddingModel());
        return Result.ok("索引重建完成：图书 " + count + " 本，规则 " + knowledge + " 条", map);
    }

    /** 助手运行统计（兜底率、平均相关度、点赞点踩等） */
    @GetMapping("/statistics")
    @RequirePermission({"log:query"})
    public Result<Map<String, Object>> statistics() {
        return Result.ok(assistantService.statistics());
    }

    /** 最近问答记录（便于核对 AI 是否按规则回答） */
    @GetMapping("/logs")
    @RequirePermission({"log:query"})
    public Result<List<Map<String, Object>>> logs(@RequestParam(defaultValue = "20") int limit) {
        return Result.ok(assistantService.recentLogs(limit));
    }
}