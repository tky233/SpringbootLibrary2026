package com.example.library.ai;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 自然语言查询理解（本地规则版「意图解析」）
 *
 * 把用户一句自然语言拆成结构化条件：
 *  - 想要的图书类型（"Python 的书" -> 计算机 / 编程语言）
 *  - 难度（"适合初学者" -> 入门）
 *  - 作者（"刘慈欣的书" -> 刘慈欣）
 *  - 是否只找有可借副本的（"能借吗"）
 *  - 是否在问位置（"在几楼"）
 *  - 是否在问借阅规则（"能借几本"）
 *
 * 大模型可用时，这些结构化条件同样会作为提示词的一部分，进一步降低幻觉概率。
 */
public final class QueryUnderstanding {

    /** 意图：打招呼 / 问图书 / 问规则 / 其他 */
    public enum Intent {
        GREETING, BOOK, RULE, UNKNOWN
    }

    /** 解析结果 */
    public record Parsed(
            String raw,
            String normalized,
            List<String> types,
            String level,
            String author,
            Boolean wantsAvailable,
            boolean asksLocation,
            boolean asksAvailability,
            Intent intent,
            Set<String> tokens,
            List<String> keywords,
            String matchedTypeKeyword) {
    }

    private static final List<String> GREETINGS = List.of("你好", "您好", "hi", "hello", "嗨", "在吗", "在不在",
            "谢谢", "感谢", "你是谁", "你能做什么", "能帮我做什么", "怎么用", "帮助", "使用说明");

    private static final List<String> AVAILABILITY_WORDS = List.of("能借", "可借", "在馆", "有货", "借得到", "有没有",
            "还有吗", "借完了", "借不到", "还没还", "可以借", "能借到");

    private static final List<String> LOCATION_WORDS = List.of("在哪", "在哪裡", "在哪里", "几楼", "几层", "哪个区",
            "哪个书架", "位置", "怎么找", "怎么去", "放在", "存放", "书架");

    private static final List<String> RULE_WORDS = List.of("借几本", "借阅规则", "续借", "逾期", "超期", "罚金", "罚款",
            "赔偿", "损坏", "丢了", "丢失", "办证", "借阅证", "挂失", "补办", "开馆", "闭馆", "开放时间", "几点",
            "座位", "自习", "研讨间", "预约", "咖啡", "饮料", "书库", "打印", "复印", "wifi", "无线网",
            "服务台", "电话", "荐购", "储物柜", "存包", "规定", "规范", "安静", "禁", "假期", "寒暑假", "考试周");

    private QueryUnderstanding() {
    }

    public static Parsed analyze(String raw, Collection<String> knownAuthors) {
        String text = raw == null ? "" : raw.trim();
        String normalized = TextVectorizer.normalize(text);
        Set<String> tokens = TextVectorizer.keywords(text);
        List<String> keywords = new ArrayList<>(tokens);

        boolean greeting = !normalized.isEmpty() && GREETINGS.stream()
                .anyMatch(word -> normalized.contains(TextVectorizer.normalize(word).replace(" ", "")));

        List<String> types = new ArrayList<>();
        String matchedKeyword = null;
        Map<String, Double> typeScores = LibraryTaxonomy.typeScores(text);
        typeScores.entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                .limit(2)
                .forEach(entry -> types.add(entry.getKey()));
        if (!types.isEmpty()) {
            matchedKeyword = types.get(0);
        }
        // 只查某个类型的关键词（如“计算机类图书”），便于前端展示“AI 理解到的条件”
        boolean asksLocation = LOCATION_WORDS.stream()
                .anyMatch(word -> normalized.contains(TextVectorizer.normalize(word)));
        boolean asksAvailability = AVAILABILITY_WORDS.stream()
                .anyMatch(word -> normalized.contains(TextVectorizer.normalize(word)));
        boolean ruleQuestion = RULE_WORDS.stream()
                .anyMatch(word -> normalized.contains(TextVectorizer.normalize(word)));

        String author = detectAuthor(normalized, knownAuthors);
        String level = LibraryTaxonomy.levelOf(text);

        Boolean wantsAvailable = null;
        if (asksAvailability) {
            boolean negative = List.of("借完了", "借不到", "没有", "还没还").stream()
                    .anyMatch(word -> normalized.contains(TextVectorizer.normalize(word)));
            wantsAvailable = !negative;
        }

        Intent intent;
        if (greeting && normalized.length() <= 24) {
            intent = Intent.GREETING;
        } else if ((!types.isEmpty() || author != null || asksLocation || asksAvailability)
                && !(ruleQuestion && types.isEmpty() && author == null)) {
            intent = Intent.BOOK;
        } else if (ruleQuestion) {
            intent = Intent.RULE;
        } else if (!types.isEmpty() || author != null) {
            intent = Intent.BOOK;
        } else {
            intent = Intent.UNKNOWN;
        }

        return new Parsed(text, normalized, types, level, author, wantsAvailable,
                asksLocation, asksAvailability, intent, tokens, keywords, matchedKeyword);
    }

    private static String detectAuthor(String normalizedQuery, Collection<String> knownAuthors) {
        if (knownAuthors == null || knownAuthors.isEmpty() || normalizedQuery.isEmpty()) {
            return null;
        }
        String query = normalizedQuery.replace(" ", "");
        for (String author : knownAuthors) {
            if (author == null || author.isBlank()) {
                continue;
            }
            String normalizedAuthor = TextVectorizer.normalize(author).replace(" ", "");
            if (normalizedAuthor.length() >= 2 && query.contains(normalizedAuthor)) {
                return author.trim();
            }
        }
        return null;
    }

    /** 供前端展示的「AI 理解到的条件」 */
    public static String describe(Parsed parsed) {
        List<String> parts = new ArrayList<>();
        if (!parsed.types().isEmpty()) {
            parts.add("类型≈" + String.join("/", parsed.types()));
        }
        if (parsed.level() != null) {
            parts.add("难度=" + parsed.level());
        }
        if (parsed.author() != null) {
            parts.add("作者=" + parsed.author());
        }
        if (Boolean.TRUE.equals(parsed.wantsAvailable())) {
            parts.add("只要有可借副本");
        }
        if (parsed.asksLocation()) {
            parts.add("问位置");
        }
        return parts.isEmpty() ? "按语义相似度检索" : String.join("，", parts);
    }

    /** 规范化单个词（供外部复用） */
    public static String normalizeWord(String word) {
        return TextVectorizer.normalize(word).replace(" ", "").toLowerCase(Locale.ROOT);
    }

    /** 关键词集合（去掉空白） */
    public static Set<String> meaningfulTokens(String text) {
        Set<String> tokens = new LinkedHashSet<>(TextVectorizer.keywords(text));
        tokens.removeIf(token -> token.isBlank() || token.length() < 2);
        return tokens;
    }
}