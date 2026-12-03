package com.example.library.ai;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 本地文本向量化工具（不依赖任何外部模型，可离线运行）
 *
 * 思路：把「中文单字 + 二元组 + 三元组 + 英文单词」通过哈希技巧投影到固定维度向量上，
 * 再叠加一层「领域概念维度」——概念词典把同义表达（入门 / 初学 / 零基础 / 小白）
 * 映射到同一维度，因此即使没有大模型，"适合初学者的 Python 书" 也能和
 * 「Python 编程：从入门到实践」这类图书产生较高的余弦相似度。
 *
 * 该实现同时作为大模型不可用时的兜底方案，保证功能可用、演示稳定。
 */
public final class TextVectorizer {

    /** 本地向量维度 */
    public static final int LOCAL_DIM = 1024;

    /** 预留给领域概念的维度数量 */
    public static final int CONCEPT_DIMS = 96;

    /** 本地向量空间标识，写入数据库时与远程向量空间区分 */
    public static final String LOCAL_SPACE = "local-hash-1024";

    private static final List<String> CONCEPT_NAMES = new ArrayList<>();
    private static final Map<String, String[]> CONCEPT_TRIGGERS = new HashMap<>();

    private static final Set<String> STOP_WORDS = Set.of(
            "的", "了", "吗", "呢", "吧", "啊", "是", "有", "和", "与", "在", "我", "你", "他", "她", "它",
            "请问", "一下", "可以", "怎么", "什么", "哪", "哪些", "多少", "如何", "是否", "一些", "这个", "那个",
            "想", "要", "能", "不能", "有没有", "帮我", "告诉", "关于", "以及", "还有", "就是", "一个"
    );

    private TextVectorizer() {
    }

    private static void concept(String name, String... triggers) {
        CONCEPT_NAMES.add(name);
        CONCEPT_TRIGGERS.put(name, triggers);
    }

    static {
        // ===== 图书内容类概念 =====
        concept("入门基础", "入门", "初学", "零基础", "新手", "小白", "基础", "通俗", "自学", "从入门到",
                "第一次", "容易", "上手", "起步", "简单", "浅显", "指南", "入门级", "初级");
        concept("进阶深入", "进阶", "深入", "高级", "精通", "底层", "原理", "源码", "权威", "全面", "详解",
                "实战", "提升", "进阶篇", "内核", "深度");
        concept("算法数据结构", "算法", "数据结构", "排序", "查找", "动态规划", "图论", "复杂度", "递归", "刷题");
        concept("编程开发", "编程", "程序", "代码", "开发", "软件", "工程师", "项目", "实现", "脚本");
        concept("语言Python", "python", "django", "flask", "pandas", "numpy");
        concept("语言Java", "java", "jvm", "spring", "maven", "javaee");
        concept("语言C家族", "c语言", "c++", "cpp", "c#", "指针", "内存管理");
        concept("数据库", "数据库", "sql", "mysql", "oracle", "索引", "事务", "关系型", "redis");
        concept("网络通信", "网络", "tcp", "http", "协议", "通信", "路由", "socket", "5g", "互联网");
        concept("操作系统", "操作系统", "linux", "内核", "进程", "线程", "unix", "shell");
        concept("人工智能", "人工智能", "机器学习", "深度学习", "神经网络", "大模型", "ai", "智能", "nlp", "推荐系统");
        concept("计算机基础", "计算机", "电脑", "硬件", "体系结构", "组成原理", "编译", "二进制");
        concept("软件工程", "软件工程", "设计模式", "架构", "uml", "需求", "测试", "重构", "敏捷");
        concept("前端开发", "前端", "html", "css", "javascript", "vue", "react", "页面");
        concept("文学小说", "小说", "文学", "故事", "作品", "作家", "长篇", "短篇", "散文", "诗歌", "阅读");
        concept("古典名著", "名著", "古典", "红楼梦", "三国", "水浒", "西游", "论语", "唐诗", "宋词", "古文", "史记");
        concept("历史", "历史", "朝代", "战争", "文明", "通史", "古代", "近代", "世界史", "中国史");
        concept("经济管理", "经济", "金融", "管理", "商业", "投资", "理财", "会计", "营销", "货币", "市场");
        concept("哲学心理", "哲学", "思想", "伦理", "心理", "逻辑", "存在", "意识", "宗教");
        concept("艺术设计", "艺术", "绘画", "音乐", "美术", "设计", "摄影", "电影", "美学", "色彩");
        concept("教育", "教育", "教学", "教师", "学习", "课程", "教法", "课堂", "学生");
        concept("考试考研", "考试", "考研", "四六级", "真题", "习题", "复试", "备考", "考点");
        concept("科普百科", "科普", "科学", "百科", "万物", "自然", "宇宙");
        concept("人物传记", "传记", "自传", "生平", "回忆录");
        concept("少儿读物", "少儿", "儿童", "绘本", "童话", "亲子");
        concept("外文图书", "外文", "英文", "原版", "english", "双语");

        // ===== 图书馆业务类概念 =====
        concept("借阅规则", "借书", "借阅", "能借", "册数", "几本", "借阅期限", "还书期限", "借期", "逾期",
                "续借", "还书");
        concept("续借", "续借", "延长", "再借", "续一次", "续期");
        concept("逾期罚金", "逾期", "超期", "罚金", "罚款", "滞纳", "违约金", "过期");
        concept("赔偿损坏", "赔偿", "赔付", "赔", "损坏", "弄坏", "丢失", "丢了", "污损", "撕页", "缺页", "水渍");
        concept("借阅证", "借阅证", "读者证", "校园卡", "办证", "挂失", "补办", "激活", "开通", "押金");
        concept("开放时间", "开馆", "开放", "几点", "开门", "关门", "闭馆", "营业", "时间", "清场", "周末", "节假日");
        concept("座位自习", "座位", "自习", "自习室", "研讨间", "占座", "座位预约", "沙发", "椅子");
        concept("咖啡饮料", "咖啡", "饮料", "奶茶", "矿泉水", "售卖", "小卖部", "买水", "拿铁", "美式");
        concept("位置书架", "位置", "几楼", "楼层", "几层", "哪个区", "书架", "分区", "在哪", "找书", "存放");
        concept("打印网络", "打印", "复印", "扫描", "wifi", "上网", "无线", "网络");
        concept("服务台", "服务台", "人工", "咨询", "客服", "电话", "联系", "邮箱");
        concept("图书荐购", "荐购", "推荐购买", "采购", "没有这本书", "建议买");
        concept("预约到书", "预约", "排队", "到书", "通知", "保留", "顺延");
        concept("储物寄存", "储物柜", "寄存", "存包", "行李", "书包");
        concept("行为规范", "安静", "禁止", "规范", "吸烟", "宠物", "占座", "文明", "饮食");
    }

    /** 是否中文（CJK）字符 */
    private static boolean isCjk(char c) {
        return Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN;
    }

    /** 文本归一化：全角转半角、转小写、去掉标点，只保留文字、数字与空格 */
    public static String normalize(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        StringBuilder builder = new StringBuilder(normalized.length());
        for (int i = 0; i < normalized.length(); i++) {
            char c = normalized.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                builder.append(c);
            } else if (Character.isWhitespace(c)) {
                builder.append(' ');
            }
        }
        return builder.toString().trim().replaceAll("\\s+", " ");
    }

    /** 本地哈希向量化 */
    public static double[] embed(String text) {
        double[] vector = new double[LOCAL_DIM];
        String normalized = normalize(text);
        if (normalized.isEmpty()) {
            return vector;
        }
        int conceptCount = Math.min(CONCEPT_NAMES.size(), CONCEPT_DIMS);
        for (int i = 0; i < conceptCount; i++) {
            String[] triggers = CONCEPT_TRIGGERS.get(CONCEPT_NAMES.get(i));
            if (triggers == null) {
                continue;
            }
            int hits = 0;
            for (String trigger : triggers) {
                if (normalized.contains(trigger)) {
                    hits++;
                }
            }
            if (hits > 0) {
                vector[i] = 1.0 + 0.35 * Math.min(hits - 1, 4);
            }
        }
        for (String token : hashedTokens(normalized)) {
            long hash = hash(token);
            int index = CONCEPT_DIMS + (int) Math.floorMod(hash, (long) (LOCAL_DIM - CONCEPT_DIMS));
            double sign = ((hash >>> 29) & 1L) == 0L ? 1.0 : -1.0;
            vector[index] += sign * tokenWeight(token);
        }
        return l2Normalize(vector);
    }

    /** 查询词和文本的「关键词重合度」，0~1 */
    public static double overlap(Collection<String> queryTokens, String text) {
        if (queryTokens == null || queryTokens.isEmpty() || text == null || text.isBlank()) {
            return 0D;
        }
        Set<String> documentTokens = keywords(text);
        double total = 0D;
        double hit = 0D;
        for (String token : queryTokens) {
            double weight = tokenWeight(token);
            total += weight;
            if (documentTokens.contains(token)) {
                hit += weight;
            }
        }
        return total <= 0 ? 0D : Math.min(1D, hit / total);
    }

    /** 提取用于关键词匹配的 token：中文二元组 / 三元组 + 英文单词 */
    public static Set<String> keywords(String text) {
        Set<String> tokens = new LinkedHashSet<>();
        if (text == null || text.isBlank()) {
            return tokens;
        }
        String normalized = normalize(text);
        String compact = normalized.replace(" ", "");
        for (int i = 0; i < compact.length(); i++) {
            char current = compact.charAt(i);
            if (!isCjk(current)) {
                continue;
            }
            if (i + 1 < compact.length() && isCjk(compact.charAt(i + 1))) {
                String bigram = compact.substring(i, i + 2);
                if (!STOP_WORDS.contains(bigram)) {
                    tokens.add(bigram);
                }
            }
            if (i + 2 < compact.length() && isCjk(compact.charAt(i + 1)) && isCjk(compact.charAt(i + 2))) {
                tokens.add(compact.substring(i, i + 3));
            }
        }
        tokens.addAll(asciiWords(normalized));
        return tokens;
    }

    /** 余弦相似度 */
    public static double cosine(double[] a, double[] b) {
        if (a == null || b == null || a.length == 0 || a.length != b.length) {
            return 0D;
        }
        double dot = 0D;
        double normA = 0D;
        double normB = 0D;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        if (normA <= 0D || normB <= 0D) {
            return 0D;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    private static List<String> asciiWords(String normalized) {
        List<String> words = new ArrayList<>();
        int start = -1;
        for (int i = 0; i <= normalized.length(); i++) {
            boolean alnum = i < normalized.length()
                    && (normalized.charAt(i) >= 'a' && normalized.charAt(i) <= 'z'
                    || normalized.charAt(i) >= '0' && normalized.charAt(i) <= '9'
                    || normalized.charAt(i) == '+' || normalized.charAt(i) == '#');
            if (alnum) {
                if (start < 0) {
                    start = i;
                }
            } else if (start >= 0) {
                if (i - start >= 2) {
                    words.add(normalized.substring(start, i));
                }
                start = -1;
            }
        }
        return words;
    }

    private static List<String> hashedTokens(String normalized) {
        List<String> tokens = new ArrayList<>();
        String compact = normalized.replace(" ", "");
        for (int i = 0; i < compact.length(); i++) {
            char current = compact.charAt(i);
            if (isCjk(current)) {
                tokens.add("u" + current);
                if (i + 1 < compact.length() && isCjk(compact.charAt(i + 1))) {
                    tokens.add("b" + compact.substring(i, i + 2));
                }
                if (i + 2 < compact.length() && isCjk(compact.charAt(i + 1)) && isCjk(compact.charAt(i + 2))) {
                    tokens.add("t" + compact.substring(i, i + 3));
                }
            }
        }
        for (String word : asciiWords(normalized)) {
            tokens.add("w" + word);
        }
        return tokens;
    }

    private static double tokenWeight(String token) {
        if (token.isEmpty()) {
            return 0D;
        }
        char prefix = token.charAt(0);
        String body = token.substring(1);
        switch (prefix) {
            case 'w':
                return 1.6D;
            case 'b':
                return STOP_WORDS.contains(body) ? 0.1D : 1.0D;
            case 'u':
                return 0.45D;
            case 't':
                return 0.35D;
            default:
                // 关键词集合里的纯文本 token
                return body.length() >= 2 && body.chars().allMatch(c -> c < 128) ? 1.6D : 1.0D;
        }
    }

    private static long hash(String token) {
        long result = 1125899906842597L;
        for (int i = 0; i < token.length(); i++) {
            result = 31 * result + token.charAt(i);
        }
        result ^= (result >>> 33);
        result *= 0xff51afd7ed558ccdL;
        result ^= (result >>> 33);
        return result;
    }

    private static double[] l2Normalize(double[] vector) {
        double norm = 0D;
        for (double value : vector) {
            norm += value * value;
        }
        if (norm <= 0D) {
            return vector;
        }
        double scale = 1D / Math.sqrt(norm);
        for (int i = 0; i < vector.length; i++) {
            vector[i] = vector[i] * scale;
        }
        return vector;
    }
}