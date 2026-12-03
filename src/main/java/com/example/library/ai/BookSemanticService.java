package com.example.library.ai;

import com.example.library.config.AiProperties;
import com.example.library.config.AsyncConfig;
import com.example.library.entity.Attachment;
import com.example.library.entity.Book;
import com.example.library.entity.Reservation;
import com.example.library.repository.AttachmentRepository;
import com.example.library.repository.BookCopyRepository;
import com.example.library.repository.BookRepository;
import com.example.library.repository.ReservationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 图书语义索引与智能搜索（作业四 · 功能一）
 *
 * 1. 索引：把每本图书的书名、作者、类型、出版社、简介、标签、位置以及类型扩展词
 *    向量化后写入 book.embedding；
 * 2. 检索：用户输入自然语言（如「适合初学者的 Python 书籍」），
 *    先做意图解析（类型 / 难度 / 作者 / 是否有货），再用
 *    「向量语义相似度 + 关键词覆盖率 + 类型/难度/库存加权」混合排序；
 * 3. 解释：为每本书给出「为什么匹配」的理由，大模型可用时再生成一句推荐摘要。
 */
@Service
public class BookSemanticService {

    private static final Logger log = LoggerFactory.getLogger(BookSemanticService.class);
    private static final String AVAILABLE = "正常";
    private static final int MAX_SEARCH_TEXT = 1800;

    private final BookRepository bookRepository;
    private final BookCopyRepository bookCopyRepository;
    private final AttachmentRepository attachmentRepository;
    private final ReservationRepository reservationRepository;
    private final EmbeddingService embeddingService;
    private final AiClient aiClient;
    private final AiProperties properties;
    private final java.util.concurrent.Executor aiExecutor;

    public BookSemanticService(BookRepository bookRepository,
                               BookCopyRepository bookCopyRepository,
                               AttachmentRepository attachmentRepository,
                               ReservationRepository reservationRepository,
                               EmbeddingService embeddingService,
                               AiClient aiClient,
                               AiProperties properties,
                               @org.springframework.beans.factory.annotation.Qualifier(AsyncConfig.AI_EXECUTOR)
                               java.util.concurrent.Executor aiExecutor) {
        this.bookRepository = bookRepository;
        this.bookCopyRepository = bookCopyRepository;
        this.attachmentRepository = attachmentRepository;
        this.reservationRepository = reservationRepository;
        this.embeddingService = embeddingService;
        this.aiClient = aiClient;
        this.properties = properties;
        this.aiExecutor = aiExecutor;
    }

    /** 命中图书 */
    public record BookHit(Book book, double score, List<String> reasons) {
    }

    /** 搜索参数 */
    public record SearchCommand(String query, Integer pageNum, Integer pageSize, String type,
                                Boolean availableOnly, boolean withAiAnswer) {
    }

    // ==================== 索引 ====================

    /** 事务提交后异步建立索引，避免影响新增/编辑图书的响应速度 */
    public void scheduleIndex(String bookId) {
        if (bookId == null || bookId.isBlank()) {
            return;
        }
        Runnable task = () -> {
            try {
                bookRepository.findById(bookId).ifPresent(this::index);
            } catch (Exception e) {
                log.warn("为图书 {} 建立语义索引失败：{}", bookId, e.getMessage());
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    aiExecutor.execute(task);
                }
            });
        } else {
            aiExecutor.execute(task);
        }
    }

    /** 同步建立单本图书的语义索引（保存动作自带事务） */
    public void index(Book book) {
        String text = searchableText(book);
        EmbeddingService.Embedded embedded = embeddingService.embed(text);
        book.setEmbedding(VectorCodec.encode(embedded.space(), embedded.vector()));
        if (book.getTags() == null || book.getTags().isBlank()) {
            String tagSource = safe(book.getTitle()) + " " + safe(book.getIntroduction()) + " "
                    + safe(book.getAuthor()) + " " + safe(book.getPublisher());
            book.setTags(String.join(" ", LibraryTaxonomy.tagsOf(tagSource, book.getType(), 5)));
        }
        if (book.getLocation() == null || book.getLocation().isBlank()) {
            book.setLocation(LibraryTaxonomy.shelfOf(book.getType(), book.getTags()));
        }
        bookRepository.save(book);
    }

    /** 全量重建索引（返回本次重算的图书数量） */
    public int reindexAll() {
        List<Book> books = bookRepository.findAll();
        int count = 0;
        for (Book book : books) {
            index(book);
            count++;
        }
        log.info("图书语义索引重建完成，共 {} 本", count);
        return count;
    }

    /** 全量重建索引（后台执行） */
    public void reindexAllAsync() {
        aiExecutor.execute(() -> {
            try {
                reindexAll();
            } catch (Exception e) {
                log.warn("重建图书语义索引失败：{}", e.getMessage());
            }
        });
    }

    /** 启动时只为「向量空间过期 / 缺少向量 / 缺少标签位置」的图书补建索引 */
    public void warmUp() {
        aiExecutor.execute(() -> {
            try {
                String expected = embeddingService.expectedSpace();
                List<Book> books = bookRepository.findAll();
                int fixed = 0;
                for (Book book : books) {
                    VectorCodec.Decoded decoded = VectorCodec.decode(book.getEmbedding());
                    boolean outdated = decoded == null || !decoded.space().equals(expected);
                    boolean missingTags = book.getTags() == null || book.getTags().isBlank();
                    boolean missingLocation = book.getLocation() == null || book.getLocation().isBlank();
                    if (outdated || missingTags || missingLocation) {
                        index(book);
                        fixed++;
                    }
                }
                log.info("图书语义索引预热完成：检查 {} 本，补建 {} 本", books.size(), fixed);
            } catch (Exception e) {
                log.warn("图书语义索引预热失败：{}", e.getMessage());
            }
        });
    }

    /** 索引状态（前端展示「已索引 x / y 本」） */
    public Map<String, Object> indexStatus() {
        List<Book> books = bookRepository.findAll();
        String expected = embeddingService.expectedSpace();
        int indexed = 0;
        for (Book book : books) {
            VectorCodec.Decoded decoded = VectorCodec.decode(book.getEmbedding());
            if (decoded != null && decoded.space().equals(expected)) {
                indexed++;
            }
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("bookTotal", books.size());
        map.put("bookIndexed", indexed);
        map.put("vectorSpace", expected);
        return map;
    }

    // ==================== 检索 ====================

    /** 智能搜索主入口 */
    public Map<String, Object> search(SearchCommand command) {
        long start = System.currentTimeMillis();
        String query = command.query() == null ? "" : command.query().trim();
        if (query.isEmpty()) {
            throw new com.example.library.common.BizException("请输入要查询的内容，例如「适合初学者的 Python 书籍」");
        }
        if (query.length() > 200) {
            query = query.substring(0, 200);
        }
        List<String> knownAuthors = bookRepository.findDistinctAuthors();
        QueryUnderstanding.Parsed parsed = QueryUnderstanding.analyze(query, knownAuthors);

        List<Book> candidates = bookRepository.findByStatusNot("已废弃");
        String typeFilter = hasText(command.type()) ? command.type().trim() : null;
        if (typeFilter != null) {
            List<Book> filtered = candidates.stream()
                    .filter(book -> typeFilter.equals(book.getType()))
                    .toList();
            if (!filtered.isEmpty()) {
                candidates = filtered;
            }
        }

        List<BookHit> hits = score(candidates, query, parsed);
        boolean onlyAvailable = Boolean.TRUE.equals(command.availableOnly())
                || Boolean.TRUE.equals(parsed.wantsAvailable());
        if (onlyAvailable) {
            hits = hits.stream().filter(hit -> stockOf(hit.book()) > 0).toList();
        }
        double threshold = thresholdFor(query, parsed);
        List<BookHit> matched = new ArrayList<>();
        for (BookHit hit : hits) {
            if (hit.score() >= threshold) {
                matched.add(hit);
            }
        }
        // 明确指名道姓（书名/作者完全命中）时，不受阈值影响
        if (matched.isEmpty() && !hits.isEmpty() && isExplicitQuery(query, parsed)) {
            matched.add(hits.get(0));
        }

        int pageNum = command.pageNum() == null || command.pageNum() < 1 ? 1 : command.pageNum();
        int pageSize = command.pageSize() == null || command.pageSize() < 1 ? 10 : Math.min(command.pageSize(), 50);
        int from = Math.min((pageNum - 1) * pageSize, matched.size());
        int to = Math.min(from + pageSize, matched.size());
        List<Map<String, Object>> rows = toRowMaps(matched.subList(from, to));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("query", query);
        result.put("understanding", QueryUnderstanding.describe(parsed));
        result.put("detectedTypes", parsed.types());
        result.put("level", parsed.level());
        result.put("author", parsed.author());
        result.put("wantAvailable", Boolean.TRUE.equals(parsed.wantsAvailable()) || onlyAvailable);
        result.put("list", rows);
        result.put("total", matched.size());
        result.put("pageNum", pageNum);
        result.put("pageSize", pageSize);
        result.put("pages", (int) Math.ceil((double) matched.size() / pageSize));
        result.put("threshold", round(threshold));
        result.put("usedAi", embeddingService.remoteAvailable());
        result.put("mode", aiClient.modeLabel());
        result.put("answer", buildSearchAnswer(query, matched, command.withAiAnswer()));
        result.put("costMs", System.currentTimeMillis() - start);
        return result;
    }

    /** 供 AI 助手使用：取最相关的若干本书 */
    public List<BookHit> topBooks(String query, int limit) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        List<String> knownAuthors = bookRepository.findDistinctAuthors();
        QueryUnderstanding.Parsed parsed = QueryUnderstanding.analyze(query, knownAuthors);
        List<BookHit> hits = score(bookRepository.findByStatusNot("已废弃"), query, parsed);
        return hits.size() > limit ? hits.subList(0, limit) : hits;
    }

    /** 找出问题中明确提到的图书（书名或作者完全命中） */
    public List<Book> matchMentionedBooks(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        String normalizedQuery = TextVectorizer.normalize(query).replace(" ", "");
        List<Book> books = bookRepository.findByStatusNot("已废弃");
        List<Book> matched = new ArrayList<>();
        for (Book book : books) {
            String title = TextVectorizer.normalize(book.getTitle()).replace(" ", "");
            if (title.length() >= 2 && normalizedQuery.contains(title)) {
                matched.add(book);
                continue;
            }
            String author = book.getAuthor() == null ? "" : TextVectorizer.normalize(book.getAuthor()).replace(" ", "");
            if (author.length() >= 2 && normalizedQuery.contains(author) && normalizedQuery.contains("书")) {
                matched.add(book);
            }
        }
        matched.sort(Comparator.comparingInt((Book book) -> book.getTitle() == null ? 0 : book.getTitle().length())
                .reversed());
        return matched;
    }

    /** 单本图书的语义相似度（助手用来判断「有没有这本书」） */
    public double scoreOf(Book book, String query) {
        EmbeddingService.Embedded queryEmbedding = embeddingService.embed(query);
        double[] localQuery = TextVectorizer.embed(query);
        return vectorScore(book, queryEmbedding, localQuery);
    }

    private List<BookHit> score(List<Book> books, String query, QueryUnderstanding.Parsed parsed) {
        EmbeddingService.Embedded queryEmbedding = embeddingService.embed(query);
        double[] localQuery = TextVectorizer.embed(query);
        Set<String> queryTokens = TextVectorizer.keywords(query);
        List<BookHit> hits = new ArrayList<>(books.size());
        for (Book book : books) {
            String text = coreText(book);
            double vector = vectorScore(book, queryEmbedding, localQuery);
            double keyword = TextVectorizer.overlap(queryTokens, text);
            double titleScore = TextVectorizer.overlap(queryTokens, book.getTitle());
            List<String> reasons = new ArrayList<>();

            double score = 0.42D * vector + 0.22D * keyword + 0.16D * titleScore;

            // 明确的英文术语 / 专业词命中（如 Python、Java、算法）权重最高，避免被「入门」这类泛词稀释
            double termBoost = termBoost(book, query, queryTokens);
            if (termBoost > 0) {
                score += termBoost;
            }

            if (!parsed.types().isEmpty() && book.getType() != null) {
                if (parsed.types().get(0).equals(book.getType())) {
                    score += 0.13D;
                    reasons.add("类型「" + book.getType() + "」与查询一致");
                } else if (parsed.types().size() > 1 && parsed.types().get(1).equals(book.getType())) {
                    score += 0.06D;
                    reasons.add("类型「" + book.getType() + "」相关");
                }
            }
            String level = parsed.level();
            if (level != null) {
                String levelText = safe(book.getTags()) + " " + safe(book.getIntroduction()) + " "
                        + safe(book.getTitle());
                boolean beginnerBook = containsAny(levelText, List.of("入门", "初学", "零基础", "新手", "小白", "通俗", "自学"));
                boolean advancedBook = containsAny(levelText, List.of("进阶", "深入", "高级", "精通", "原理", "底层", "源码"));
                if ("入门".equals(level) && beginnerBook) {
                    score += 0.12D;
                    reasons.add("标签/简介显示适合初学者");
                } else if ("进阶".equals(level) && advancedBook) {
                    score += 0.12D;
                    reasons.add("标签/简介显示属于进阶读物");
                } else if ("入门".equals(level) && advancedBook) {
                    score -= 0.08D;
                }
            }
            if (parsed.author() != null && book.getAuthor() != null
                    && TextVectorizer.normalize(book.getAuthor())
                    .contains(TextVectorizer.normalize(parsed.author()))) {
                score += 0.10D;
                reasons.add("作者命中：" + book.getAuthor());
            }
            if (titleScore >= 0.6D) {
                reasons.add("书名高度匹配");
            }
            List<String> matchedTokens = matchedTokens(queryTokens, text);
            if (!matchedTokens.isEmpty() && keyword >= 0.2D) {
                reasons.add("简介/标签命中：" + String.join("、", matchedTokens.subList(0,
                        Math.min(3, matchedTokens.size()))));
            }
            if (stockOf(book) > 0 && Boolean.TRUE.equals(parsed.wantsAvailable())) {
                score += 0.05D;
                reasons.add("当前可借 " + stockOf(book) + " 本");
            }
            hits.add(new BookHit(book, Math.min(1D, Math.max(0D, score)), reasons));
        }
        // 同分时按创建时间倒序，保证结果稳定
        hits.sort(Comparator.comparingDouble(BookHit::score).reversed()
                .thenComparing(hit -> hit.book().getCreateTime(),
                        Comparator.nullsLast(Comparator.reverseOrder())));
        return hits;
    }

    private double vectorScore(Book book, EmbeddingService.Embedded queryEmbedding, double[] localQuery) {
        return vectorScore(book, queryEmbedding, localQuery, searchableText(book));
    }

    private double vectorScore(Book book, EmbeddingService.Embedded queryEmbedding,
                               double[] localQuery, String text) {
        double cosine = embeddingService.similarity(queryEmbedding.vector(), queryEmbedding.space(),
                VectorCodec.decode(book.getEmbedding()), text, localQuery);
        // 文本向量余弦在 0.2~0.8 之间最有用，做一次线性拉伸，让区分度更明显
        return Math.max(0D, Math.min(1D, (cosine - 0.10D) / 0.75D));
    }

    private double thresholdFor(String query, QueryUnderstanding.Parsed parsed) {
        double base = embeddingService.remoteAvailable()
                ? properties.getMinBookScore()
                : Math.max(0.15D, properties.getMinBookScore() - 0.06D);
        if (isExplicitQuery(query, parsed)) {
            base = Math.max(0.12D, base - 0.08D);
        }
        return base;
    }

    private boolean isExplicitQuery(String query, QueryUnderstanding.Parsed parsed) {
        if (parsed.author() != null) {
            return true;
        }
        String normalized = TextVectorizer.normalize(query).replace(" ", "");
        for (Book book : bookRepository.findByStatusNot("已废弃")) {
            String title = TextVectorizer.normalize(book.getTitle()).replace(" ", "");
            if (title.length() >= 3 && normalized.contains(title)) {
                return true;
            }
        }
        return false;
    }

    /** 生成「AI 推荐摘要」（大模型可用时由大模型总结，否则用模板话术） */
    private String buildSearchAnswer(String query, List<BookHit> matched, boolean withAiAnswer) {
        if (matched.isEmpty()) {
            return "没有找到与「" + query + "」相关的馆藏图书。可以换一种说法（例如「适合初学者的 Python 书籍」），"
                    + "或到 1F 服务台请工作人员协助查找。";
        }
        if (withAiAnswer && aiClient.remoteReady()) {
            StringBuilder context = new StringBuilder();
            int index = 1;
            for (BookHit hit : matched.subList(0, Math.min(6, matched.size()))) {
                Book book = hit.book();
                context.append(index++).append(". 《").append(book.getTitle()).append("》")
                        .append(book.getAuthor()).append("｜").append(book.getType())
                        .append("｜标签：").append(safe(book.getTags()))
                        .append("｜简介：").append(safe(book.getIntroduction()))
                        .append("｜可借：").append(stockOf(book)).append(" 本\n");
            }
            String system = "你是图书馆的选书助手。只能依据给定的候选图书回答，不得编造书名、作者或数据。";
            String user = "用户的查询：" + query + "\n候选图书：\n" + context
                    + "\n请用 2 句话以内说明这些书为什么符合用户需求，并指出最适合的一本（必须使用候选列表中的书名）。"
                    + "如果候选与需求并不完全匹配，也要如实说明。";
            java.util.Optional<String> answer = aiClient.chat(system, user);
            if (answer.isPresent()) {
                return answer.get();
            }
        }
        StringBuilder builder = new StringBuilder();
        builder.append("语义理解：").append(QueryUnderstanding.describe(
                QueryUnderstanding.analyze(query, bookRepository.findDistinctAuthors())))
                .append("。共找到 ").append(matched.size()).append(" 本相关图书：");
        for (int i = 0; i < Math.min(3, matched.size()); i++) {
            Book book = matched.get(i).book();
            builder.append(i == 0 ? "" : "；").append("《").append(book.getTitle()).append("》")
                    .append("（").append(book.getAuthor()).append("，").append(book.getType())
                    .append("，可借 ").append(stockOf(book)).append(" 本）");
        }
        if (matched.size() > 3) {
            builder.append(" 等");
        }
        builder.append("。");
        return builder.toString();
    }

    /** 图书的「核心文本」：只包含图书真实字段，用于关键词匹配（不含扩展词，避免虚高） */
    public String coreText(Book book) {
        return safe(book.getTitle()) + " " + safe(book.getAuthor()) + " " + safe(book.getType()) + " "
                + safe(book.getPublisher()) + " " + safe(book.getIntroduction()) + " "
                + safe(book.getTags()) + " " + safe(book.getLocation());
    }

    /** 图书检索用的可搜索文本（核心文本 + 类型/标签扩展词，专供向量化，提升语义召回） */
    public String searchableText(Book book) {
        String text = coreText(book) + " " + LibraryTaxonomy.shelfOf(book.getType()) + " "
                + typeExpansion(book.getType()) + " " + tagExpansion(book.getTags());
        return text.length() > MAX_SEARCH_TEXT ? text.substring(0, MAX_SEARCH_TEXT) : text;
    }

    /**
     * 术语命中加权：
     * 查询中的英文术语（Python / Java / TCP 等）与专业名词如果出现在书名里 +0.12，
     * 出现在类型或标签里 +0.05，上限 +0.24。这样「适合初学者的 Python 书」不会被
     * 「××入门」这类只有难度词命中的图书挤到前面。
     */
    private double termBoost(Book book, String query, Set<String> queryTokens) {
        String title = TextVectorizer.normalize(book.getTitle()).replace(" ", "");
        String type = TextVectorizer.normalize(book.getType());
        String tags = TextVectorizer.normalize(book.getTags());
        String normalizedQuery = TextVectorizer.normalize(query).replace(" ", "");
        double boost = 0D;
        Set<String> terms = new LinkedHashSet<>();
        for (String token : queryTokens) {
            if (token.length() >= 2 && token.chars().allMatch(c -> c < 128)) {
                terms.add(token);
            }
        }
        for (String term : terms) {
            if (title.contains(term)) {
                boost += 0.12D;
            } else if (type.contains(term) || tags.contains(term)) {
                boost += 0.05D;
            } else if (normalizedQuery.length() <= 12 && term.length() >= 4) {
                boost -= 0.02D;
            }
        }
        return Math.max(-0.06D, Math.min(0.24D, boost));
    }

    /** 图书类型扩展词：让「写代码的书」也能召回计算机类图书 */
    private String typeExpansion(String type) {
        if (type == null) {
            return "";
        }
        return switch (type) {
            case "计算机" -> "编程 程序 代码 开发 软件 算法 数据结构 网络 数据库 操作系统 人工智能 机器学习 计算机科学 工程师";
            case "编程语言" -> "编程 语言 语法 代码 开发 框架 项目 实战 入门 python java c c++ go javascript 前端 后端";
            case "文学" -> "小说 散文 诗歌 故事 作品 作家 名著 阅读 文学";
            case "古典文学" -> "名著 古典 古文 红楼梦 三国演义 水浒传 西游记 论语 唐诗 宋词 国学";
            case "历史" -> "历史 朝代 战争 文明 通史 古代 近代 世界史 中国史 人物";
            case "经济" -> "经济 金融 投资 理财 货币 市场 商业 管理 会计 营销";
            case "哲学" -> "哲学 思想 伦理 逻辑 心理 存在 人生 智慧";
            case "艺术" -> "艺术 绘画 音乐 美术 设计 摄影 电影 美学 色彩 创作";
            case "教育" -> "教育 教学 教师 课程 课堂 教法 学习方法 学生";
            default -> "";
        };
    }

    /** 标签扩展词：让「初学者」这类词与「入门」标签互通 */
    private String tagExpansion(String tags) {
        if (tags == null || tags.isBlank()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        if (tags.contains("入门")) {
            builder.append("入门 初学 初学者 零基础 新手 小白 自学 通俗 简单 ");
        }
        if (tags.contains("进阶")) {
            builder.append("进阶 深入 高级 精通 原理 底层 权威 ");
        }
        if (tags.contains("实战")) {
            builder.append("实战 实践 项目 案例 应用 ");
        }
        if (tags.contains("教材")) {
            builder.append("教材 教程 课本 课程 大学 ");
        }
        if (tags.contains("经典")) {
            builder.append("经典 名著 权威 必读 ");
        }
        return builder.toString();
    }

    /** 转换为前端行数据（含封面、副本统计、匹配理由） */
    public List<Map<String, Object>> toRowMaps(Collection<BookHit> hits) {
        List<Map<String, Object>> rows = new ArrayList<>(hits.size());
        if (hits.isEmpty()) {
            return rows;
        }
        List<String> ids = hits.stream().map(hit -> hit.book().getId()).toList();
        Map<String, String> covers = new HashMap<>();
        for (Attachment attachment : attachmentRepository.findByBizTypeAndBizIdIn(Attachment.BIZ_BOOK, ids)) {
            if (Attachment.TYPE_COVER.equals(attachment.getImageType())) {
                covers.putIfAbsent(attachment.getBizId(), attachment.getUrl());
            }
        }
        Map<String, long[]> copyStats = new HashMap<>();
        for (Object[] row : bookCopyRepository.countGroupByBookIds(ids)) {
            copyStats.put(String.valueOf(row[0]), new long[]{
                    ((Number) row[1]).longValue(),
                    row[2] == null ? 0L : ((Number) row[2]).longValue()
            });
        }
        Map<String, Long> reserved = new HashMap<>();
        for (Object[] row : reservationRepository.countGroupByBookIds(ids,
                List.of(Reservation.STATUS_WAITING, Reservation.STATUS_NOTIFIED))) {
            reserved.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }
        for (BookHit hit : hits) {
            Book book = hit.book();
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", book.getId());
            map.put("title", book.getTitle());
            map.put("author", book.getAuthor());
            map.put("type", book.getType());
            map.put("publisher", book.getPublisher());
            map.put("days", book.getDays());
            map.put("price", book.getPrice());
            map.put("stock", book.getStock());
            map.put("status", book.getStatus());
            map.put("introduction", book.getIntroduction());
            map.put("tags", book.getTags());
            map.put("tagList", splitTags(book.getTags()));
            map.put("location", book.getLocation() == null || book.getLocation().isBlank() ? LibraryTaxonomy.shelfOf(book.getType(), book.getTags()) : book.getLocation());
            map.put("coverUrl", covers.get(book.getId()));
            long[] stats = copyStats.getOrDefault(book.getId(), new long[]{0L, 0L});
            map.put("copyCount", stats[0]);
            map.put("borrowedCount", stats[1]);
            map.put("reservedCount", reserved.getOrDefault(book.getId(), 0L));
            map.put("score", round(hit.score()));
            map.put("scorePercent", Math.round(hit.score() * 100));
            map.put("reasons", hit.reasons());
            rows.add(map);
        }
        return rows;
    }

    /** 标签字符串 -> 列表 */
    public List<String> splitTags(String tags) {
        if (tags == null || tags.isBlank()) {
            return List.of();
        }
        List<String> list = new ArrayList<>();
        for (String tag : tags.split("[\\s,，]+")) {
            if (!tag.isBlank() && !list.contains(tag)) {
                list.add(tag);
            }
        }
        return list;
    }

    private int stockOf(Book book) {
        return book.getStock() == null ? 0 : book.getStock();
    }

    private List<String> matchedTokens(Set<String> queryTokens, String text) {
        List<String> matched = new ArrayList<>();
        Set<String> documentTokens = TextVectorizer.keywords(text);
        for (String token : queryTokens) {
            if (documentTokens.contains(token) && token.length() >= 2) {
                matched.add(token);
            }
            if (matched.size() >= 5) {
                break;
            }
        }
        return matched;
    }

    private boolean containsAny(String text, List<String> words) {
        if (text == null || text.isBlank()) {
            return false;
        }
        for (String word : words) {
            if (text.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private String safe(String text) {
        return text == null ? "" : text;
    }

    private boolean hasText(String text) {
        return text != null && !text.isBlank();
    }

    private double round(double value) {
        return Math.round(value * 1000D) / 1000D;
    }
}