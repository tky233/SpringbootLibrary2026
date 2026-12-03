package com.example.library.ai;

import com.example.library.common.BizException;
import com.example.library.config.AiProperties;
import com.example.library.entity.AiChatLog;
import com.example.library.entity.Book;
import com.example.library.entity.User;
import com.example.library.repository.AiChatLogRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 悬浮 AI 助手（作业四 · 功能三）：基于「图书馆管理规则文档 + 图书信息表」的 RAG 问答
 *
 * 一条问答的完整链路：
 *  1. 问题理解：判断是在问图书、问规则还是打招呼，并抽取类型 / 难度 / 作者等条件；
 *  2. 召回：知识库混合检索（向量 + 关键词）与图书语义检索；
 *  3. 证据门槛：最高相关度低于阈值（或既没有规则也没有图书命中）→ 直接返回固定的兜底话术；
 *  4. 生成：大模型可用时用严格提示词「只依据资料回答」，不可用时用规则原文拼装答案；
 *  5. 校验：过滤 NO_ANSWER、长度、数值一致性（回答里的数字必须能在资料中找到）；
 *  6. 记录：写入 ai_chatlog，记录命中资料、相关度、是否大模型、耗时，便于统计与优化。
 */
@Service
public class AssistantService {

    private static final Logger log = LoggerFactory.getLogger(AssistantService.class);

    private static final int MAX_QUESTION_LENGTH = 300;
    private static final int MAX_ANSWER_LENGTH = 800;
    private static final int MAX_SESSIONS = 500;
    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\d+(?:\\.\\d+)?");

    private final KnowledgeService knowledgeService;
    private final BookSemanticService bookSemanticService;
    private final AiClient aiClient;
    private final AiProperties properties;
    private final AiChatLogRepository chatLogRepository;
    private final LibraryRuleBook ruleBook;
    private final ObjectMapper objectMapper;

    /** 会话上下文：sessionId -> 最近几轮问答（内存即可，重启后自动清空） */
    private final Map<String, Deque<Turn>> sessions = Collections.synchronizedMap(
            new LinkedHashMap<>(16, 0.75F, true) {
                private static final long serialVersionUID = 1L;

                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Deque<Turn>> eldest) {
                    return size() > MAX_SESSIONS;
                }
            });

    public AssistantService(KnowledgeService knowledgeService,
                            BookSemanticService bookSemanticService,
                            AiClient aiClient,
                            AiProperties properties,
                            AiChatLogRepository chatLogRepository,
                            LibraryRuleBook ruleBook,
                            ObjectMapper objectMapper) {
        this.knowledgeService = knowledgeService;
        this.bookSemanticService = bookSemanticService;
        this.aiClient = aiClient;
        this.properties = properties;
        this.chatLogRepository = chatLogRepository;
        this.ruleBook = ruleBook;
        this.objectMapper = objectMapper;
    }

    /** 一轮对话 */
    public record Turn(String question, String answer, String intent, String focus, boolean grounded) {
    }

    /** 助手入口 */
    @Transactional
    public Map<String, Object> chat(String sessionId, String message, User user) {
        long start = System.currentTimeMillis();
        String question = message == null ? "" : message.trim();
        if (question.isEmpty()) {
            throw new BizException("请输入要咨询的问题，例如「图书馆几点开馆」");
        }
        if (question.length() > MAX_QUESTION_LENGTH) {
            question = question.substring(0, MAX_QUESTION_LENGTH);
        }
        String session = sessionId == null || sessionId.isBlank() ? "anonymous" : sessionId.trim();

        List<String> knownAuthors = bookSemanticService.matchMentionedBooks(question).stream()
                .map(Book::getAuthor).filter(author -> author != null && !author.isBlank()).distinct().toList();
        QueryUnderstanding.Parsed parsed = QueryUnderstanding.analyze(question, knownAuthors);

        List<KnowledgeService.Hit> knowledgeHits = knowledgeService.search(question, properties.getKnowledgeTopK());
        List<BookSemanticService.BookHit> bookHits = bookHitsFor(question, parsed, knowledgeHits);

        boolean greeting = parsed.intent() == QueryUnderstanding.Intent.GREETING;
        boolean hasBookEvidence = !bookHits.isEmpty();
        boolean hasKnowledgeEvidence = !knowledgeHits.isEmpty();

        // 馆藏类提问（「图书馆有××的书吗」）：必须真的召回图书才算有资料，
        // 避免用「图书荐购」这类弱相关规则答非所问
        if (!greeting && hasKnowledgeEvidence && !hasBookEvidence && isCollectionAsk(question)) {
            hasKnowledgeEvidence = false;
            knowledgeHits = List.of();
        }

        // 2.5 多轮补全：只有在「当前这句明显是追问」且本轮证据不足时，
        //     才把「上一轮问题 + 本轮问题」合起来再召回一次，避免把无关新问题强行关联到旧话题
        boolean rewritten = false;
        if (!greeting && !hasBookEvidence && !hasKnowledgeEvidence && isFollowUp(question)) {
            String previous = previousQuestion(session);
            if (previous != null) {
                String rewrittenQuery = previous + " " + question;
                List<KnowledgeService.Hit> retryKnowledge = knowledgeService.search(rewrittenQuery,
                        properties.getKnowledgeTopK());
                List<BookSemanticService.BookHit> retryBooks = bookHitsFor(rewrittenQuery,
                        QueryUnderstanding.analyze(rewrittenQuery, knownAuthors), retryKnowledge);
                if (!retryKnowledge.isEmpty() || !retryBooks.isEmpty()) {
                    knowledgeHits = retryKnowledge;
                    bookHits = retryBooks;
                    hasKnowledgeEvidence = !knowledgeHits.isEmpty();
                    hasBookEvidence = !bookHits.isEmpty();
                    rewritten = true;
                }
            }
        }

        boolean hasEvidence = hasKnowledgeEvidence || hasBookEvidence;
        String intent = greeting ? "CHAT" : (hasBookEvidence ? "BOOK" : (hasKnowledgeEvidence ? "RULE" : "UNKNOWN"));
        double topScore = topScore(knowledgeHits, bookHits);

        String answer;
        boolean grounded;
        boolean usedAi = false;
        String answerSource;
        if (greeting) {
            answer = greetingAnswer(user);
            grounded = false;
            answerSource = "内置引导语";
        } else if (!hasEvidence) {
            answer = properties.getFallbackAnswer();
            grounded = false;
            answerSource = "兜底话术";
        } else {
            String localAnswer = buildLocalAnswer(question, knowledgeHits, bookHits, parsed);
            String context = buildContext(knowledgeHits, bookHits);
            Optional<String> llmAnswer = generateWithModel(question, context, session);
            if (llmAnswer.isPresent() && isRefusal(llmAnswer.get())) {
                // 大模型作为「证据裁判」判定资料不足以回答：尊重它的判断，返回兜底话术
                log.info("大模型判定资料不足，返回兜底话术。问题：{}；最高相关度：{}", question, round(topScore));
                answer = properties.getFallbackAnswer();
                grounded = false;
                answerSource = "兜底话术（资料不足）";
            } else if (llmAnswer.isPresent() && passesValidation(llmAnswer.get(), context)) {
                answer = llmAnswer.get();
                usedAi = true;
                answerSource = "大模型生成";
                grounded = true;
            } else {
                answer = localAnswer;
                answerSource = "资料原文";
                grounded = true;
            }
        }
        answer = trimAnswer(answer);

        List<Map<String, Object>> sources = buildSources(knowledgeHits, bookHits);
        long cost = System.currentTimeMillis() - start;

        AiChatLog chatLog = saveLog(session, question, answer, intent, grounded, usedAi, topScore, sources, cost, user);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("answer", answer);
        result.put("grounded", grounded);
        result.put("usedAi", usedAi);
        result.put("mode", aiClient.modeLabel());
        result.put("intent", intent);
        result.put("answerSource", answerSource);
        result.put("topScore", round(topScore));
        result.put("sources", sources);
        result.put("suggestions", suggestions(intent, hasEvidence));
        result.put("sessionId", session);
        result.put("logId", chatLog == null ? null : chatLog.getId());
        result.put("costMs", cost);
        result.put("questionRewritten", rewritten);
        rememberTurn(session, new Turn(question, answer, intent, focusOf(bookHits, knowledgeHits), grounded));
        return result;
    }

    /** 会话历史 */
    public List<Map<String, Object>> history(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return List.of();
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (AiChatLog row : chatLogRepository.findTop20BySessionIdOrderByCreateTimeAsc(sessionId)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("question", row.getQuestion());
            item.put("answer", row.getAnswer());
            item.put("grounded", row.getGrounded());
            item.put("usedAi", row.getUsedAi());
            item.put("topScore", row.getTopScore());
            item.put("feedback", row.getFeedback());
            item.put("createTime", row.getCreateTime());
            list.add(item);
        }
        return list;
    }

    /** 用户反馈（点赞 / 点踩），用于统计与后续优化 */
    @Transactional
    public void feedback(String logId, String feedback, String note) {
        if (logId == null || logId.isBlank()) {
            throw new BizException("缺少会话记录 id");
        }
        AiChatLog row = chatLogRepository.findById(logId)
                .orElseThrow(() -> new BizException("会话记录不存在"));
        String value = feedback == null ? "" : feedback.trim().toUpperCase();
        if (!value.equals("LIKE") && !value.equals("DISLIKE")) {
            throw new BizException("反馈只能是 LIKE 或 DISLIKE");
        }
        row.setFeedback(value);
        row.setFeedbackNote(note == null ? null : note.trim());
        chatLogRepository.save(row);
    }

    /** 助手相关的统计指标（用于验证「回答准确性」的改进效果） */
    public Map<String, Object> statistics() {
        long total = chatLogRepository.count();
        long grounded = chatLogRepository.countByGrounded(true);
        long usedAi = chatLogRepository.countByUsedAi(true);
        double averageScore = total == 0 ? 0D : chatLogRepository.averageTopScore();
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("total", total);
        map.put("grounded", grounded);
        map.put("fallback", total - grounded);
        map.put("fallbackRate", total == 0 ? 0D : round((double) (total - grounded) / total));
        map.put("usedAi", usedAi);
        map.put("usedAiRate", total == 0 ? 0D : round((double) usedAi / total));
        map.put("averageTopScore", round(averageScore));
        map.put("like", chatLogRepository.countByFeedback("LIKE"));
        map.put("dislike", chatLogRepository.countByFeedback("DISLIKE"));
        map.put("knowledgeCount", knowledgeService.count());
        map.put("mode", aiClient.modeLabel());
        map.putAll(bookSemanticService.indexStatus());
        return map;
    }

    /** 最近若干条问答记录（管理员排查 / 助教核对用） */
    public List<Map<String, Object>> recentLogs(int limit) {
        int size = Math.max(1, Math.min(limit, 100));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (AiChatLog row : chatLogRepository.findAllByOrderByCreateTimeDesc(PageRequest.of(0, size))) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.getId());
            item.put("username", row.getUsername());
            item.put("role", row.getRole());
            item.put("question", row.getQuestion());
            item.put("answer", row.getAnswer());
            item.put("intent", row.getIntent());
            item.put("grounded", row.getGrounded());
            item.put("usedAi", row.getUsedAi());
            item.put("topScore", row.getTopScore());
            item.put("costMs", row.getCostMs());
            item.put("feedback", row.getFeedback());
            item.put("createTime", row.getCreateTime());
            rows.add(item);
        }
        return rows;
    }

    // ==================== 内部方法 ====================

    /** 是否为「馆里有没有这本书 / 这类书」的提问（荐购类问题不在此列，仍由规则回答） */
    private boolean isCollectionAsk(String question) {
        if (question == null || question.isBlank()) {
            return false;
        }
        if (question.matches(".*(推荐|荐购|建议|采购|订购).*")) {
            return false;
        }
        return question.matches(".*(有没有|是否有|能借到|借得到|找得到|有).{0,14}(书|图书|读物|教材).*");
    }

    /** 是否为「接着上一句问」的追问（如「那它能借吗」「几天」「在哪里」） */
    private boolean isFollowUp(String question) {
        if (question == null || question.isBlank()) {
            return false;
        }
        String normalized = TextVectorizer.normalize(question);
        if (normalized.length() > 22) {
            return false;
        }
        List<String> markers = List.of("那", "那么", "它", "她", "他", "这", "该", "还", "呢", "吗",
                "几天", "多久", "多少钱", "在哪", "怎么借", "可以吗", "能不能", "还能", "续借");
        for (String marker : markers) {
            if (normalized.contains(marker)) {
                return true;
            }
        }
        return normalized.length() <= 6;
    }

    /** 图书召回：优先使用问题中明确提到的图书，否则做语义检索 */
    private List<BookSemanticService.BookHit> bookHitsFor(String question,
                                                          QueryUnderstanding.Parsed parsed,
                                                          List<KnowledgeService.Hit> knowledgeHits) {
        List<Book> mentioned = bookSemanticService.matchMentionedBooks(question);
        if (!mentioned.isEmpty()) {
            // 同名图书（不同批次入库）只保留可借数量最多的一条，避免重复回答
            Map<String, Book> unique = new LinkedHashMap<>();
            for (Book book : mentioned) {
                String key = book.getTitle() == null ? book.getId() : book.getTitle().trim();
                Book exists = unique.get(key);
                if (exists == null || (book.getStock() == null ? 0 : book.getStock())
                        > (exists.getStock() == null ? 0 : exists.getStock())) {
                    unique.put(key, book);
                }
            }
            List<BookSemanticService.BookHit> hits = new ArrayList<>();
            for (Book book : unique.values()) {
                if (hits.size() >= 3) {
                    break;
                }
                hits.add(new BookSemanticService.BookHit(book, 0.99D, List.of("问题中明确提到该图书")));
            }
            return hits;
        }
        // 只有在问题看起来像在找书时才做图书检索，避免把「几点开馆」误判成找书
        boolean bookLike = parsed.intent() == QueryUnderstanding.Intent.BOOK
                || parsed.asksLocation()
                || parsed.asksAvailability()
                || !parsed.types().isEmpty()
                || parsed.author() != null
                || question.contains("书");
        if (!bookLike) {
            return List.of();
        }
        if (!knowledgeHits.isEmpty() && knowledgeHits.get(0).score() >= 0.75D && !parsed.asksLocation()
                && !parsed.asksAvailability() && parsed.types().isEmpty() && parsed.author() == null) {
            return List.of();
        }
        List<BookSemanticService.BookHit> hits = bookSemanticService.topBooks(question, properties.getBookTopK());
        List<BookSemanticService.BookHit> filtered = new ArrayList<>();
        for (BookSemanticService.BookHit hit : hits) {
            if (hit.score() >= 0.30D) {
                filtered.add(hit);
            }
        }
        return filtered;
    }

    /** 规则原文 + 图书信息拼装成本地答案（大模型不可用时的兜底，保证「只按规则回答」） */
    private String buildLocalAnswer(String question,
                                    List<KnowledgeService.Hit> knowledgeHits,
                                    List<BookSemanticService.BookHit> bookHits,
                                    QueryUnderstanding.Parsed parsed) {
        StringBuilder builder = new StringBuilder();
        if (!bookHits.isEmpty()) {
            BookSemanticService.BookHit top = bookHits.get(0);
            Book book = top.book();
            builder.append("《").append(book.getTitle()).append("》")
                    .append(book.getAuthor() == null ? "" : "（" + book.getAuthor() + "）")
                    .append(" 的馆藏信息：\n")
                    .append("· 存放位置：").append(book.getLocation() == null || book.getLocation().isBlank()
                            ? LibraryTaxonomy.shelfOf(book.getType(), book.getTags()) : book.getLocation()).append('\n')
                    .append("· 当前可借：").append(book.getStock() == null ? 0 : book.getStock()).append(" 本")
                    .append(book.getStock() != null && book.getStock() <= 0 ? "（已全部借出，可预约）" : "").append('\n')
                    .append("· 借阅期限：").append(book.getDays() == null ? "以借阅记录为准" : book.getDays() + " 天")
                    .append("；价格：¥").append(String.format("%.2f", book.getPrice() == null ? 0D : book.getPrice()))
                    .append('\n');
            if (book.getTags() != null && !book.getTags().isBlank()) {
                builder.append("· 标签：").append(book.getTags()).append('\n');
            }
            for (int i = 1; i < Math.min(3, bookHits.size()); i++) {
                Book other = bookHits.get(i).book();
                builder.append("· 相关图书：《").append(other.getTitle()).append("》")
                        .append(other.getLocation() == null ? "" : "（" + other.getLocation() + "）")
                        .append("，可借 ").append(other.getStock() == null ? 0 : other.getStock()).append(" 本\n");
            }
        }
        if (!knowledgeHits.isEmpty()) {
            if (builder.length() > 0) {
                builder.append('\n');
            }
            int limit = relevanceLimit(knowledgeHits);
            for (int i = 0; i < limit; i++) {
                KnowledgeService.Hit hit = knowledgeHits.get(i);
                builder.append("【").append(hit.title()).append("】").append(hit.content()).append('\n');
            }
        }
        if (builder.length() == 0) {
            return properties.getFallbackAnswer();
        }
        return builder.toString().trim();
    }

    /** 只取与最高分接近的规则，避免把不相干规则拼进答案 */
    private int relevanceLimit(List<KnowledgeService.Hit> hits) {
        double best = hits.get(0).score();
        int limit = 1;
        for (int i = 1; i < hits.size() && i < 3; i++) {
            if (hits.get(i).score() >= best * 0.82D && hits.get(i).score() >= knowledgeService.threshold()) {
                limit++;
            } else {
                break;
            }
        }
        return limit;
    }

    /** 拼接给大模型的参考资料 */
    private String buildContext(List<KnowledgeService.Hit> knowledgeHits, List<BookSemanticService.BookHit> bookHits) {
        StringBuilder builder = new StringBuilder();
        int index = 1;
        for (KnowledgeService.Hit hit : knowledgeHits) {
            builder.append(index++).append(". [规则] ").append(hit.title()).append("：")
                    .append(hit.content()).append('\n');
        }
        for (BookSemanticService.BookHit hit : bookHits) {
            Book book = hit.book();
            builder.append(index++).append(". [图书] 《").append(book.getTitle()).append("》")
                    .append(" 作者：").append(book.getAuthor())
                    .append("；类型：").append(book.getType())
                    .append("；出版社：").append(book.getPublisher())
                    .append("；位置：").append(book.getLocation() == null
                            ? LibraryTaxonomy.shelfOf(book.getType(), book.getTags()) : book.getLocation())
                    .append("；可借：").append(book.getStock() == null ? 0 : book.getStock()).append(" 本")
                    .append("；借阅期限：").append(book.getDays() == null ? "以借阅记录为准" : book.getDays() + " 天")
                    .append("；价格：").append(book.getPrice() == null ? "未知" : book.getPrice() + " 元")
                    .append("；标签：").append(book.getTags() == null ? "" : book.getTags())
                    .append("；简介：").append(book.getIntroduction() == null ? "" : book.getIntroduction())
                    .append('\n');
        }
        return builder.toString().trim();
    }

    /** 大模型生成答案（严格约束 + 多轮上下文） */
    private Optional<String> generateWithModel(String question, String context, String session) {
        if (!aiClient.remoteReady() || context.isBlank()) {
            return Optional.empty();
        }
        String system = "你是「" + ruleBook.name() + "」的 AI 助手，7×24 小时在线为读者服务。\n"
                + "必须遵守以下规则：\n"
                + "1. 只能使用【参考资料】中的事实回答，禁止编造、猜测或补充资料里没有的信息（时间、价格、册数、楼层、电话等一律以资料为准）。\n"
                + "2. 如果【参考资料】不足以回答问题，只输出 NO_ANSWER，不要输出任何其他文字。\n"
                + "3. 用简体中文回答，先给结论再给必要细节，不超过 120 字；不要使用 markdown 标题、表情符号、编号列表。\n"
                + "4. 如果资料中同时有图书信息与规则，优先回答这本书的具体信息（位置、可借数量、期限、价格）。\n"
                + "5. 不要出现「根据资料」「参考资料显示」这类说法，直接像馆员一样回答。";
        StringBuilder user = new StringBuilder();
        user.append("【参考资料】\n").append(context).append("\n\n");
        String previousQuestion = previousQuestion(session);
        String previousAnswer = previousAnswer(session);
        if (previousQuestion != null && previousAnswer != null) {
            user.append("【上一轮对话】\n读者：").append(previousQuestion).append('\n')
                    .append("助手：").append(previousAnswer).append("\n\n");
        }
        user.append("【读者问题】\n").append(question);
        return aiClient.chat(system, user.toString(), properties.getTemperature());
    }

    /** 大模型是否明确表示「资料不足」 */
    private boolean isRefusal(String answer) {
        if (answer == null) {
            return false;
        }
        String text = answer.trim();
        return text.contains("NO_ANSWER")
                || text.startsWith("抱歉，暂时没有查询到相关信息")
                || text.contains("资料不足")
                || text.contains("无法回答")
                || text.contains("没有相关信息");
    }

    /** 答案校验：NO_ANSWER、长度、数值一致性 */
    private boolean passesValidation(String answer, String context) {
        if (answer == null || answer.isBlank()) {
            return false;
        }
        String text = answer.trim();
        if (text.contains("NO_ANSWER") || text.contains("暂无资料") || text.contains("无法回答")) {
            return false;
        }
        if (text.length() > MAX_ANSWER_LENGTH) {
            return false;
        }
        if (!properties.isStrictNumberCheck()) {
            return true;
        }
        Set<String> contextNumbers = numbers(context);
        Set<String> answerNumbers = numbers(text);
        if (answerNumbers.isEmpty()) {
            return true;
        }
        int unsupported = 0;
        for (String number : answerNumbers) {
            if (!contextNumbers.contains(number)) {
                unsupported++;
            }
        }
        if (unsupported > 0) {
            log.info("AI 回答中的数字未在资料中找到（{} 个），本次改用资料原文回答", unsupported);
        }
        return unsupported == 0;
    }

    private Set<String> numbers(String text) {
        Set<String> set = new LinkedHashSet<>();
        if (text == null) {
            return set;
        }
        Matcher matcher = NUMBER_PATTERN.matcher(text);
        while (matcher.find()) {
            String number = matcher.group();
            if (number.endsWith(".0")) {
                number = number.substring(0, number.length() - 2);
            }
            set.add(number);
        }
        return set;
    }

    /** 命中资料列表（前端展示「依据」）：只保留与最高分接近的前 3 条，避免无关资料干扰阅读 */
    private List<Map<String, Object>> buildSources(List<KnowledgeService.Hit> knowledgeHits,
                                                   List<BookSemanticService.BookHit> bookHits) {
        List<Map<String, Object>> sources = new ArrayList<>();
        double best = 0D;
        for (KnowledgeService.Hit hit : knowledgeHits) {
            best = Math.max(best, hit.score());
        }
        double floor = Math.max(knowledgeService.threshold(), best * 0.7D);
        int knowledgeCount = 0;
        for (KnowledgeService.Hit hit : knowledgeHits) {
            if (hit.score() < floor || knowledgeCount >= 3) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("type", "规则");
            item.put("title", hit.title());
            item.put("snippet", hit.content().length() > 80 ? hit.content().substring(0, 80) + "…" : hit.content());
            item.put("score", round(hit.score()));
            sources.add(item);
            knowledgeCount++;
        }
        int bookCount = 0;
        for (BookSemanticService.BookHit hit : bookHits) {
            if (bookCount >= 3) {
                break;
            }
            Book book = hit.book();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("type", "图书");
            item.put("title", "《" + book.getTitle() + "》");
            item.put("snippet", (book.getLocation() == null ? LibraryTaxonomy.shelfOf(book.getType(), book.getTags()) : book.getLocation())
                    + "，可借 " + (book.getStock() == null ? 0 : book.getStock()) + " 本");
            item.put("score", round(hit.score()));
            sources.add(item);
            bookCount++;
        }
        return sources;
    }

    /** 快捷追问 */
    private List<String> suggestions(String intent, boolean hasEvidence) {
        if (!hasEvidence) {
            return List.of("图书馆几点开馆？", "一次能借几本书？", "怎么办理借阅证？");
        }
        return switch (intent) {
            case "BOOK" -> List.of("这本书在哪个书架？", "现在还能借吗？", "可以续借吗？");
            case "RULE" -> List.of("逾期怎么收费？", "图书丢了怎么赔？", "自习座位需要预约吗？");
            default -> List.of("有什么适合初学者的 Python 书？", "咖啡屋在哪里？", "怎么续借？");
        };
    }

    private String greetingAnswer(User user) {
        String name = user == null ? "读者" : user.getName();
        return "你好，" + name + "！我是图书馆 AI 助手，7×24 小时在线。"
                + "可以问我：图书有没有、在哪个书架、能借几本、续借与逾期规则、借阅证办理、座位与研讨间、咖啡屋位置等。"
                + "如果问到馆内没有的信息，我会如实告诉你。";
    }

    private double topScore(List<KnowledgeService.Hit> knowledgeHits, List<BookSemanticService.BookHit> bookHits) {
        double top = 0D;
        if (!knowledgeHits.isEmpty()) {
            top = Math.max(top, knowledgeHits.get(0).score());
        }
        if (!bookHits.isEmpty()) {
            top = Math.max(top, bookHits.get(0).score());
        }
        return top;
    }

    private String focusOf(List<BookSemanticService.BookHit> bookHits, List<KnowledgeService.Hit> knowledgeHits) {
        if (!bookHits.isEmpty()) {
            return "《" + bookHits.get(0).book().getTitle() + "》";
        }
        if (!knowledgeHits.isEmpty()) {
            return knowledgeHits.get(0).title();
        }
        return "";
    }

    private String trimAnswer(String answer) {
        String text = answer == null ? "" : answer.trim();
        if (text.length() > MAX_ANSWER_LENGTH) {
            text = text.substring(0, MAX_ANSWER_LENGTH) + "…";
        }
        return text;
    }

    private void rememberTurn(String sessionId, Turn turn) {
        Deque<Turn> turns = sessions.computeIfAbsent(sessionId, key -> new ArrayDeque<>());
        synchronized (turns) {
            turns.addLast(turn);
            while (turns.size() > 4) {
                turns.removeFirst();
            }
        }
    }

    private Turn lastTurn(String sessionId) {
        Deque<Turn> turns = sessions.get(sessionId);
        if (turns == null) {
            return null;
        }
        synchronized (turns) {
            // 只取「有资料依据」的那一轮作为上下文，
            // 这样中间穿插一句「今天天气怎么样」（兜底回答）不会污染后续追问
            for (java.util.Iterator<Turn> iterator = turns.descendingIterator(); iterator.hasNext(); ) {
                Turn turn = iterator.next();
                if (turn.grounded()) {
                    return turn;
                }
            }
            return null;
        }
    }

    private String previousQuestion(String sessionId) {
        Turn turn = lastTurn(sessionId);
        return turn == null ? null : turn.question();
    }

    private String previousAnswer(String sessionId) {
        Turn turn = lastTurn(sessionId);
        return turn == null ? null : turn.answer();
    }

    private AiChatLog saveLog(String sessionId, String question, String answer, String intent, boolean grounded,
                              boolean usedAi, double topScore, List<Map<String, Object>> sources, long cost,
                              User user) {
        try {
            AiChatLog row = new AiChatLog();
            row.setSessionId(sessionId);
            if (user != null) {
                row.setUserId(user.getId());
                row.setUsername(user.getName());
                row.setRole(user.getRole());
            }
            row.setQuestion(truncate(question, 500));
            row.setAnswer(truncate(answer, 2000));
            row.setIntent(intent);
            row.setGrounded(grounded);
            row.setUsedAi(usedAi);
            row.setMode(truncate(aiClient.modeLabel(), 80));
            row.setTopScore(round(topScore));
            row.setSources(truncate(objectMapper.writeValueAsString(sources), 1500));
            row.setCostMs(cost);
            row.setAskTime(LocalDateTime.now());
            return chatLogRepository.save(row);
        } catch (Exception e) {
            log.warn("保存 AI 助手会话日志失败：{}", e.getMessage());
            return null;
        }
    }

    private String truncate(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() <= max ? text : text.substring(0, max);
    }

    private double round(double value) {
        return Math.round(value * 1000D) / 1000D;
    }
}