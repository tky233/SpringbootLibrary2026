package com.example.library.ai;

import com.example.library.config.AiProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 启动初始化：把规则文档同步进知识库、为图书补建语义索引
 *
 * 两个动作都是「幂等 + 增量」的：
 *  - 规则：按标题 upsert，规则文件里删掉的旧规则会同步删除，避免新旧规则冲突；
 *  - 图书：只处理向量空间过期 / 缺标签 / 缺位置的图书，重启不会重复调用模型。
 */
@Component
@Order(20)
public class AiBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AiBootstrap.class);

    private final KnowledgeService knowledgeService;
    private final BookSemanticService bookSemanticService;
    private final AiProperties properties;
    private final AiClient aiClient;

    public AiBootstrap(KnowledgeService knowledgeService,
                       BookSemanticService bookSemanticService,
                       AiProperties properties,
                       AiClient aiClient) {
        this.knowledgeService = knowledgeService;
        this.bookSemanticService = bookSemanticService;
        this.properties = properties;
        this.aiClient = aiClient;
    }

    @Override
    public void run(ApplicationArguments args) {
        log.info("============================================================");
        log.info("AI 助手运行模式：{}", aiClient.modeLabel());
        if (!aiClient.remoteEnabled()) {
            log.warn("未配置大模型 API Key（环境变量 LIBRARY_AI_API_KEY），"
                    + "智能搜索与 AI 助手将使用本地语义引擎，功能可用但语义理解能力弱于大模型");
        } else {
            log.info("大模型接口：{}，对话模型：{}，向量模型：{}",
                    properties.trimmedBaseUrl(), properties.getChatModel(), properties.getEmbeddingModel());
        }
        if (properties.isSeedOnStartup()) {
            try {
                knowledgeService.syncRules();
            } catch (Exception e) {
                log.error("同步图书馆规则知识库失败", e);
            }
        }
        if (properties.isIndexOnStartup()) {
            bookSemanticService.warmUp();
        }
        log.info("============================================================");
    }
}