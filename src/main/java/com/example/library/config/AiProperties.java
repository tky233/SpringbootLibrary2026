package com.example.library.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 大模型（AI）相关配置：application.yml 中的 library.ai.*
 *
 * 采用 OpenAI 兼容协议，可对接 DeepSeek、通义千问（DashScope 兼容模式）、
 * 硅基流动、Moonshot、智谱等任何兼容 /chat/completions 与 /embeddings 的服务。
 *
 * 未配置 api-key 时系统不会报错，而是自动降级为「本地语义引擎」
 * （字符 n-gram + 领域概念向量的哈希向量化），保证没有网络 / 没有密钥也能演示。
 */
@Component
@ConfigurationProperties(prefix = "library.ai")
public class AiProperties {

    /** 总开关：false 时一律使用本地语义引擎 */
    private boolean enabled = true;

    /** OpenAI 兼容协议的基础地址，例如 https://dashscope.aliyuncs.com/compatible-mode/v1 */
    private String baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1";

    /** API Key，建议通过环境变量 LIBRARY_AI_API_KEY 注入，不要写进仓库 */
    private String apiKey = "";

    /** 对话模型 */
    private String chatModel = "qwen-plus";

    /** 向量模型 */
    private String embeddingModel = "text-embedding-v4";

    /** 向量维度（部分模型支持 dimensions 参数） */
    private int embeddingDim = 1024;

    /** 是否向向量接口传 dimensions 参数（老模型如 text-embedding-v2 不支持，可设为 false） */
    private boolean sendDimensions = true;

    /** 建立连接超时（秒） */
    private int connectTimeoutSeconds = 10;

    /** 读取超时（秒） */
    private int readTimeoutSeconds = 45;

    /** 生成答案的温度，越低越稳定、越少发挥 */
    private double temperature = 0.2;

    /** 知识库召回条数 */
    private int knowledgeTopK = 5;

    /** 图书召回条数 */
    private int bookTopK = 5;

    /** 知识库最低相关度（低于该值视为「没有相关信息」） */
    private double minKnowledgeScore = 0.38;

    /** 图书检索最低相关度 */
    private double minBookScore = 0.28;

    /** 没有任何相关资料时的固定回答（作业要求原文） */
    private String fallbackAnswer = "抱歉，暂时没有查询到相关信息，请前往一楼人工服务台咨询";

    /** 启动时同步知识库（规则文档） */
    private boolean seedOnStartup = true;

    /** 启动时为全部图书建立语义索引 */
    private boolean indexOnStartup = true;

    /** 数值一致性校验：回答中的数字必须能在资料中找到，否则回退到资料原文 */
    private boolean strictNumberCheck = true;

    public boolean isRemoteEnabled() {
        return enabled && apiKey != null && !apiKey.isBlank();
    }

    public String trimmedBaseUrl() {
        String url = baseUrl == null ? "" : baseUrl.trim();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getChatModel() {
        return chatModel;
    }

    public void setChatModel(String chatModel) {
        this.chatModel = chatModel;
    }

    public String getEmbeddingModel() {
        return embeddingModel;
    }

    public void setEmbeddingModel(String embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    public int getEmbeddingDim() {
        return embeddingDim;
    }

    public void setEmbeddingDim(int embeddingDim) {
        this.embeddingDim = embeddingDim;
    }

    public boolean isSendDimensions() {
        return sendDimensions;
    }

    public void setSendDimensions(boolean sendDimensions) {
        this.sendDimensions = sendDimensions;
    }

    public int getConnectTimeoutSeconds() {
        return connectTimeoutSeconds;
    }

    public void setConnectTimeoutSeconds(int connectTimeoutSeconds) {
        this.connectTimeoutSeconds = connectTimeoutSeconds;
    }

    public int getReadTimeoutSeconds() {
        return readTimeoutSeconds;
    }

    public void setReadTimeoutSeconds(int readTimeoutSeconds) {
        this.readTimeoutSeconds = readTimeoutSeconds;
    }

    public double getTemperature() {
        return temperature;
    }

    public void setTemperature(double temperature) {
        this.temperature = temperature;
    }

    public int getKnowledgeTopK() {
        return knowledgeTopK;
    }

    public void setKnowledgeTopK(int knowledgeTopK) {
        this.knowledgeTopK = knowledgeTopK;
    }

    public int getBookTopK() {
        return bookTopK;
    }

    public void setBookTopK(int bookTopK) {
        this.bookTopK = bookTopK;
    }

    public double getMinKnowledgeScore() {
        return minKnowledgeScore;
    }

    public void setMinKnowledgeScore(double minKnowledgeScore) {
        this.minKnowledgeScore = minKnowledgeScore;
    }

    public double getMinBookScore() {
        return minBookScore;
    }

    public void setMinBookScore(double minBookScore) {
        this.minBookScore = minBookScore;
    }

    public String getFallbackAnswer() {
        return fallbackAnswer;
    }

    public void setFallbackAnswer(String fallbackAnswer) {
        this.fallbackAnswer = fallbackAnswer;
    }

    public boolean isSeedOnStartup() {
        return seedOnStartup;
    }

    public void setSeedOnStartup(boolean seedOnStartup) {
        this.seedOnStartup = seedOnStartup;
    }

    public boolean isIndexOnStartup() {
        return indexOnStartup;
    }

    public void setIndexOnStartup(boolean indexOnStartup) {
        this.indexOnStartup = indexOnStartup;
    }

    public boolean isStrictNumberCheck() {
        return strictNumberCheck;
    }

    public void setStrictNumberCheck(boolean strictNumberCheck) {
        this.strictNumberCheck = strictNumberCheck;
    }
}