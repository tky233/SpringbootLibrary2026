package com.example.library.ai;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 图书馆领域词表：图书类型同义词、难度标签、内容标签、书架位置映射。
 *
 * 这些词表是「不依赖大模型也能理解用户意图」的关键：
 * - 用于图书分类（新增图书自动归类、打标签）；
 * - 用于自然语言查询的意图解析（识别用户想要的类型、难度、是否要有可借副本）；
 * - 用于书架位置推导（图书信息表没有位置时按类型推导到具体书架）。
 */
public final class LibraryTaxonomy {

    private LibraryTaxonomy() {
    }

    /** 图书类型 -> 触发词 */
    private static final Map<String, List<String>> TYPE_TRIGGERS = new LinkedHashMap<>();

    /** 标签 -> 触发词 */
    private static final Map<String, List<String>> TAG_TRIGGERS = new LinkedHashMap<>();

    /** 类型 -> 书架位置（与《图书馆管理规则》第七节保持一致） */
    private static final Map<String, String> SHELF_BY_TYPE = new LinkedHashMap<>();

    static {
        TYPE_TRIGGERS.put("计算机", List.of("计算机", "电脑", "算法", "数据结构", "计算机网络", "操作系统", "数据库",
                "人工智能", "机器学习", "深度学习", "编程", "程序设计", "软件", "代码", "开发", "程序员", "架构",
                "设计模式", "编译", "体系结构", "信息安全", "大数据", "云计算", "python", "java"));
        TYPE_TRIGGERS.put("编程语言", List.of("编程语言", "语言入门", "语法", "java", "python", "c语言", "c++", "go",
                "rust", "javascript", "前端", "后端", "框架", "spring"));
        TYPE_TRIGGERS.put("文学", List.of("文学", "小说", "散文", "诗歌", "故事", "作品", "作家", "长篇", "短篇", "随笔"));
        TYPE_TRIGGERS.put("古典文学", List.of("古典文学", "名著", "古籍", "红楼梦", "三国演义", "水浒传", "西游记",
                "论语", "唐诗", "宋词", "诗经", "史记", "古文"));
        TYPE_TRIGGERS.put("历史", List.of("历史", "朝代", "战争", "文明", "通史", "古代", "近代", "世界史", "中国史", "考古"));
        TYPE_TRIGGERS.put("经济", List.of("经济", "金融", "投资", "理财", "货币", "市场", "商业", "会计", "营销", "管理"));
        TYPE_TRIGGERS.put("哲学", List.of("哲学", "思想", "伦理", "逻辑", "存在", "宗教", "心理"));
        TYPE_TRIGGERS.put("艺术", List.of("艺术", "绘画", "音乐", "美术", "设计", "摄影", "电影", "美学", "色彩"));
        TYPE_TRIGGERS.put("教育", List.of("教育", "教学", "教师", "课程", "课堂", "教法", "学习方法"));

        TAG_TRIGGERS.put("入门", List.of("入门", "初学", "零基础", "新手", "小白", "通俗", "自学", "上手", "浅显", "简明", "指南"));
        TAG_TRIGGERS.put("进阶", List.of("进阶", "深入", "高级", "精通", "原理", "底层", "源码", "内核", "权威", "全面", "详解"));
        TAG_TRIGGERS.put("经典", List.of("经典", "名著", "圣经", "之作", "权威"));
        TAG_TRIGGERS.put("教材", List.of("教材", "教程", "课本", "高等学校", "大学", "课程", "导论"));
        TAG_TRIGGERS.put("实战", List.of("实战", "实践", "项目", "案例", "应用", "开发"));
        TAG_TRIGGERS.put("面试", List.of("面试", "求职", "刷题", "笔试"));
        TAG_TRIGGERS.put("算法", List.of("算法", "数据结构", "排序", "图论", "动态规划", "复杂度", "递归"));
        TAG_TRIGGERS.put("人工智能", List.of("人工智能", "机器学习", "深度学习", "神经网络", "大模型", "nlp", "推荐系统"));
        TAG_TRIGGERS.put("数据库", List.of("数据库", "sql", "mysql", "oracle", "索引", "事务", "redis"));
        TAG_TRIGGERS.put("网络", List.of("网络", "tcp", "http", "协议", "通信", "路由"));
        TAG_TRIGGERS.put("操作系统", List.of("操作系统", "linux", "内核", "进程", "线程", "unix"));
        TAG_TRIGGERS.put("软件工程", List.of("软件工程", "设计模式", "架构", "重构", "测试", "需求", "敏捷"));
        TAG_TRIGGERS.put("编程语言", List.of("编程", "java", "python", "c语言", "c++", "go语言", "javascript", "语言"));
        TAG_TRIGGERS.put("前端", List.of("前端", "html", "css", "javascript", "vue", "react", "页面"));
        TAG_TRIGGERS.put("后端", List.of("后端", "服务端", "spring", "框架", "接口", "微服务"));
        TAG_TRIGGERS.put("大数据", List.of("大数据", "数据挖掘", "spark", "hadoop", "数据分析"));
        TAG_TRIGGERS.put("云计算", List.of("云计算", "容器", "docker", "kubernetes", "运维"));
        TAG_TRIGGERS.put("小说", List.of("小说", "长篇", "短篇", "故事", "作品", "作家"));
        TAG_TRIGGERS.put("名著", List.of("名著", "古典", "红楼梦", "三国", "水浒", "西游", "论语", "诗词"));
        TAG_TRIGGERS.put("散文", List.of("散文", "随笔", "诗歌", "诗词"));
        TAG_TRIGGERS.put("传记", List.of("传记", "自传", "生平", "回忆录"));
        TAG_TRIGGERS.put("历史", List.of("历史", "史记", "朝代", "战争", "文明", "通史"));
        TAG_TRIGGERS.put("经济", List.of("经济", "金融", "投资", "理财", "货币", "市场"));
        TAG_TRIGGERS.put("管理", List.of("管理", "组织", "领导", "战略", "营销", "会计"));
        TAG_TRIGGERS.put("哲学", List.of("哲学", "思想", "伦理", "逻辑", "存在"));
        TAG_TRIGGERS.put("心理学", List.of("心理", "情绪", "认知", "行为"));
        TAG_TRIGGERS.put("艺术", List.of("艺术", "绘画", "音乐", "美术", "设计", "摄影", "电影", "美学"));
        TAG_TRIGGERS.put("教育", List.of("教育", "教学", "教师", "课堂", "教法"));
        TAG_TRIGGERS.put("科普", List.of("科普", "科学", "百科", "自然", "宇宙"));
        TAG_TRIGGERS.put("少儿", List.of("少儿", "儿童", "绘本", "童话", "亲子"));
        TAG_TRIGGERS.put("考试", List.of("考试", "考研", "四六级", "真题", "习题", "备考", "考点"));
        TAG_TRIGGERS.put("外文", List.of("外文", "英文", "原版", "english", "双语"));
        TAG_TRIGGERS.put("文学", List.of("文学", "散文", "诗歌", "小说"));

        SHELF_BY_TYPE.put("计算机", "3F A 区 · A06 计算机基础与网络书架");
        SHELF_BY_TYPE.put("编程语言", "3F A 区 · A05 编程语言与开发实践书架");
        SHELF_BY_TYPE.put("文学", "2F B 区 · B01 小说书架");
        SHELF_BY_TYPE.put("古典文学", "2F B 区 · B02 名著与古典文学书架");
        SHELF_BY_TYPE.put("历史", "3F C 区 · C01 历史书架");
        SHELF_BY_TYPE.put("经济", "3F C 区 · C02 经济与管理书架");
        SHELF_BY_TYPE.put("哲学", "3F C 区 · C03 哲学与心理学书架");
        SHELF_BY_TYPE.put("艺术", "3F C 区 · C04 艺术与设计书架");
        SHELF_BY_TYPE.put("教育", "3F C 区 · C05 教育书架");
    }

    /** 未知类型的兜底位置 */
    public static final String DEFAULT_SHELF = "3F C 区 · 综合书架（可到 1F 服务台确认）";

    /** 全部已知类型 */
    public static List<String> knownTypes() {
        return new ArrayList<>(TYPE_TRIGGERS.keySet());
    }

    /** 一段文本命中各类型的得分（0~1，命中词数越多得分越高） */
    public static Map<String, Double> typeScores(String text) {
        String normalized = TextVectorizer.normalize(text);
        Map<String, Double> scores = new LinkedHashMap<>();
        if (normalized.isEmpty()) {
            return scores;
        }
        TYPE_TRIGGERS.forEach((type, triggers) -> {
            int hits = 0;
            int strongest = 0;
            for (String trigger : triggers) {
                String keyword = normalizeTrigger(trigger);
                if (!keyword.isEmpty() && normalized.contains(keyword)) {
                    hits++;
                    strongest = Math.max(strongest, keyword.length());
                }
            }
            if (hits > 0) {
                double score = Math.min(1D, 0.45D + 0.2D * hits + 0.03D * strongest);
                scores.put(type, score);
            }
        });
        return scores;
    }

    /** 最可能的类型，识别不出返回 null */
    public static String bestType(String text) {
        Map<String, Double> scores = typeScores(text);
        return scores.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);
    }

    /** 难度：入门 / 进阶 / null */
    public static String levelOf(String text) {
        String normalized = TextVectorizer.normalize(text);
        int beginner = 0;
        int advanced = 0;
        for (String trigger : TAG_TRIGGERS.get("入门")) {
            if (normalized.contains(normalizeTrigger(trigger))) {
                beginner++;
            }
        }
        for (String trigger : TAG_TRIGGERS.get("进阶")) {
            if (normalized.contains(normalizeTrigger(trigger))) {
                advanced++;
            }
        }
        if (beginner == 0 && advanced == 0) {
            return null;
        }
        return beginner >= advanced ? "入门" : "进阶";
    }

    /** 依据文本内容推导标签（按命中次数排序，最多 limit 个） */
    public static List<String> tagsOf(String text, String type, int limit) {
        String normalized = TextVectorizer.normalize(text);
        Map<String, Integer> hits = new LinkedHashMap<>();
        TAG_TRIGGERS.forEach((tag, triggers) -> {
            int score = 0;
            for (String trigger : triggers) {
                String keyword = normalizeTrigger(trigger);
                if (!keyword.isEmpty() && normalized.contains(keyword)) {
                    score++;
                }
            }
            if (score > 0) {
                hits.put(tag, score);
            }
        });
        List<String> tags = new ArrayList<>(hits.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .map(Map.Entry::getKey)
                .toList());
        // 类型本身作为标签补充，保证每本书至少有 2 个标签
        if (type != null && !type.isBlank() && !tags.contains(type)) {
            tags.add(0, type);
        }
        String level = levelOf(text);
        if (level != null && !tags.contains(level)) {
            tags.add(level);
        }
        List<String> result = new ArrayList<>();
        for (String tag : tags) {
            if (!result.contains(tag)) {
                result.add(tag);
            }
            if (result.size() >= Math.max(2, limit)) {
                break;
            }
        }
        if (result.isEmpty()) {
            result.add(type == null || type.isBlank() ? "综合" : type);
            result.add("馆藏");
        }
        if (result.size() == 1) {
            result.add("馆藏");
        }
        return result;
    }

    /** 依据类型推导书架位置 */
    public static String shelfOf(String type) {
        return shelfOf(type, null);
    }

    /** 依据类型 + 标签推导书架位置（文学类会细分小说 / 名著 / 散文诗歌） */
    public static String shelfOf(String type, String tags) {
        if (type == null || type.isBlank()) {
            return DEFAULT_SHELF;
        }
        String trimmed = type.trim();
        if ("文学".equals(trimmed) && tags != null) {
            if (tags.contains("散文") || tags.contains("诗歌") || tags.contains("随笔")) {
                return "2F B 区 · B03 散文诗歌书架";
            }
            if (tags.contains("名著") || tags.contains("古典")) {
                return "2F B 区 · B02 名著与古典文学书架";
            }
        }
        return SHELF_BY_TYPE.getOrDefault(trimmed, DEFAULT_SHELF);
    }

    /** 是否为已知类型 */
    public static boolean isKnownType(String type) {
        return type != null && SHELF_BY_TYPE.containsKey(type.trim());
    }

    private static String normalizeTrigger(String trigger) {
        return TextVectorizer.normalize(trigger).replace(" ", "").toLowerCase(Locale.ROOT);
    }
}