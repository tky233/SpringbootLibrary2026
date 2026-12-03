package com.example.library.ai;

import com.example.library.config.AiProperties;
import com.example.library.entity.Knowledge;
import com.example.library.repository.KnowledgeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 知识库服务：规则文档入库、混合检索（向量语义 + 关键词）
 *
 * 混合打分公式：
 *     score = 0.50 * 向量余弦相似度 + 0.32 * 关键词覆盖率 + 0.18 * 标题命中率 (+0.06 关键词精确命中加成)
 * 这样既能理解「初学」「小白」这类同义表达（向量负责），
 * 又能保证「续借」「罚金」这种业务词被准确命中（关键词负责）。
 */
@Service
public class KnowledgeService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeService.class);

    public static final String SOURCE_RULE = "RULE";
    private static final int MAX_CONTENT_LENGTH = 1500;

    private final KnowledgeRepository knowledgeRepository;
    private final LibraryRuleBook ruleBook;
    private final EmbeddingService embeddingService;
    private final AiProperties properties;

    public KnowledgeService(KnowledgeRepository knowledgeRepository,
                            LibraryRuleBook ruleBook,
                            EmbeddingService embeddingService,
                            AiProperties properties) {
        this.knowledgeRepository = knowledgeRepository;
        this.ruleBook = ruleBook;
        this.embeddingService = embeddingService;
        this.properties = properties;
    }

    /** 检索命中项 */
    public record Hit(String title, String sectionKey, String sectionTitle, String content,
                      double score, List<String> keywords) {
    }

    /** 把规则文档同步进 knowledge 表（可重复执行：新增/更新/删除过期规则） */
    @Transactional
    public synchronized Map<String, Object> syncRules() {
        List<LibraryRuleBook.RuleItem> items = ruleBook.items();
        Map<String, Object> result = new LinkedHashMap<>();
        if (items.isEmpty()) {
            result.put("inserted", 0);
            result.put("updated", 0);
            result.put("removed", 0);
            result.put("total", knowledgeRepository.count());
            return result;
        }
        Set<String> titles = new HashSet<>();
        int inserted = 0;
        int updated = 0;
        int reindexed = 0;
        for (LibraryRuleBook.RuleItem item : items) {
            Knowledge row = knowledgeRepository.findFirstByTitle(item.title()).orElse(null);
            boolean isNew = row == null;
            if (isNew) {
                row = new Knowledge();
                inserted++;
            } else {
                updated++;
            }
            row.setTitle(truncate(item.title(), 60));
            row.setContent(truncate(item.content(), MAX_CONTENT_LENGTH));
            row.setKeywords(truncate(String.join(" ", item.keywords()), 500));
            row.setSection(truncate(item.sectionKey() + "|" + item.sectionTitle(), 80));
            row.setSource(SOURCE_RULE);

            String text = row.getTitle() + " " + row.getContent() + " " + row.getKeywords();
            VectorCodec.Decoded decoded = VectorCodec.decode(row.getEmbedding());
            boolean needVector = decoded == null || !decoded.space().equals(expectedSpace());
            if (needVector && isNew) {
                EmbeddingService.Embedded embedded = embeddingService.embed(text);
                row.setEmbedding(VectorCodec.encode(embedded.space(), embedded.vector()));
                reindexed++;
            }
            knowledgeRepository.save(row);
            titles.add(row.getTitle());
        }
        // 规则文件里已经不存在的旧规则，从知识库删除，避免新旧规则冲突（AI 答错的主要原因之一）
        int removed = 0;
        for (Knowledge stale : knowledgeRepository.findBySource(SOURCE_RULE)) {
            if (!titles.contains(stale.getTitle())) {
                knowledgeRepository.delete(stale);
                removed++;
            }
        }
        // 统一重算一次向量，保证与新模型空间一致
        List<Knowledge> rows = knowledgeRepository.findAll();
        for (Knowledge row : rows) {
            VectorCodec.Decoded decoded = VectorCodec.decode(row.getEmbedding());
            if (decoded == null || !decoded.space().equals(expectedSpace())) {
                String text = row.getTitle() + " " + row.getContent() + " "
                        + (row.getKeywords() == null ? "" : row.getKeywords());
                EmbeddingService.Embedded embedded = embeddingService.embed(text);
                row.setEmbedding(VectorCodec.encode(embedded.space(), embedded.vector()));
                knowledgeRepository.save(row);
                reindexed++;
            }
        }
        result.put("inserted", inserted);
        result.put("updated", updated);
        result.put("removed", removed);
        result.put("reindexed", reindexed);
        result.put("total", knowledgeRepository.count());
        log.info("知识库同步完成：新增 {} 条，更新 {} 条，删除 {} 条，重算向量 {} 条，共 {} 条",
                inserted, updated, removed, reindexed, knowledgeRepository.count());
        return result;
    }

    /** 全部重算向量（切换向量模型后调用） */
    @Transactional
    public synchronized int reindexAll() {
        List<Knowledge> rows = knowledgeRepository.findAll();
        int count = 0;
        for (Knowledge row : rows) {
            String text = row.getTitle() + " " + row.getContent() + " "
                    + (row.getKeywords() == null ? "" : row.getKeywords());
            EmbeddingService.Embedded embedded = embeddingService.embed(text);
            row.setEmbedding(VectorCodec.encode(embedded.space(), embedded.vector()));
            knowledgeRepository.save(row);
            count++;
        }
        return count;
    }

    public long count() {
        return knowledgeRepository.count();
    }

    /** 混合检索（只返回达到阈值的结果） */
    public List<Hit> search(String query, int topK) {
        return search(query, topK, true);
    }

    /** 混合检索（返回全部候选，由调用方自行判断是否有资料） */
    public List<Hit> searchRaw(String query, int topK) {
        return search(query, topK, false);
    }

    private List<Hit> search(String query, int topK, boolean applyThreshold) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        List<Knowledge> rows = knowledgeRepository.findAll();
        if (rows.isEmpty()) {
            return List.of();
        }
        EmbeddingService.Embedded queryEmbedding = embeddingService.embed(query);
        double[] localQuery = TextVectorizer.embed(query);
        Set<String> queryTokens = TextVectorizer.keywords(query);
        String normalized = TextVectorizer.normalize(query);

        List<Hit> hits = new ArrayList<>();
        for (Knowledge row : rows) {
            String text = row.getTitle() + " " + row.getContent() + " "
                    + (row.getKeywords() == null ? "" : row.getKeywords());
            double vectorScore = embeddingService.similarity(queryEmbedding.vector(), queryEmbedding.space(),
                    VectorCodec.decode(row.getEmbedding()), text, localQuery);
            vectorScore = Math.max(0D, Math.min(1D, vectorScore));
            double keywordScore = TextVectorizer.overlap(queryTokens, text);
            double titleScore = TextVectorizer.overlap(queryTokens, row.getTitle());
            double score = 0.50D * vectorScore + 0.32D * keywordScore + 0.18D * titleScore;
            if (row.getKeywords() != null && containsAny(normalized, row.getKeywords())) {
                score += 0.06D;
            }
            hits.add(new Hit(row.getTitle(), sectionKey(row.getSection()), sectionTitle(row.getSection()),
                    row.getContent(), Math.min(1D, score), splitKeywords(row.getKeywords())));
        }
        hits.sort(Comparator.comparingDouble(Hit::score).reversed());
        List<Hit> limited = hits.size() > topK ? new ArrayList<>(hits.subList(0, topK)) : hits;
        if (!applyThreshold || limited.isEmpty()) {
            return limited;
        }
        double threshold = threshold();
        List<Hit> filtered = new ArrayList<>();
        for (Hit hit : limited) {
            if (hit.score() >= threshold) {
                filtered.add(hit);
            }
        }
        return filtered;
    }

    /** 当前生效的相似度阈值（本地向量空间噪声更大，阈值适当放宽） */
    public double threshold() {
        return embeddingService.remoteAvailable()
                ? properties.getMinKnowledgeScore()
                : Math.max(0.15D, properties.getMinKnowledgeScore() - 0.08D);
    }

    private String expectedSpace() {
        return embeddingService.expectedSpace();
    }

    private String sectionKey(String section) {
        int index = section == null ? -1 : section.indexOf('|');
        return index > 0 ? section.substring(0, index) : "";
    }

    private String sectionTitle(String section) {
        int index = section == null ? -1 : section.indexOf('|');
        return index >= 0 && index < section.length() - 1 ? section.substring(index + 1) : (section == null ? "" : section);
    }

    private boolean containsAny(String normalizedQuery, String keywordLine) {
        if (normalizedQuery.isEmpty() || keywordLine == null || keywordLine.isBlank()) {
            return false;
        }
        for (String keyword : keywordLine.split("\\s+")) {
            String normalizedKeyword = TextVectorizer.normalize(keyword).replace(" ", "");
            if (normalizedKeyword.length() >= 2 && normalizedQuery.contains(normalizedKeyword)) {
                return true;
            }
        }
        return false;
    }

    private List<String> splitKeywords(String keywords) {
        if (keywords == null || keywords.isBlank()) {
            return List.of();
        }
        List<String> list = new ArrayList<>();
        for (String keyword : keywords.split("\\s+")) {
            if (!keyword.isBlank()) {
                list.add(keyword);
            }
        }
        return list;
    }

    private String truncate(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() <= max ? text : text.substring(0, max);
    }
}