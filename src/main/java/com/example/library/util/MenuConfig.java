package com.example.library.util;

import com.example.library.entity.User;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 首页功能卡配置
 *
 * 与作业二保持一致：不同角色登录后显示不同的功能卡，
 * 只有用户真正拥有该权限（hasPermission）时才会显示。
 */
public final class MenuConfig {

    private MenuConfig() {
    }

    /** 每种角色首页显示的功能卡（顺序即显示顺序） */
    private static final Map<String, String[]> ROLE_CARDS = new LinkedHashMap<>();

    /** 权限编码 -> {标题, 说明, 跳转地址, 图标} */
    private static final Map<String, String[]> CARD_DETAIL = new LinkedHashMap<>();

    static {
        ROLE_CARDS.put("管理员", new String[]{
                "ai:search", "ai:rules", "user:query", "loan:query", "stats", "borrow", "return", "review",
                "reservation:manage", "log:query", "myReservations"
        });
        ROLE_CARDS.put("学生", new String[]{"ai:search", "ai:rules", "borrow", "return", "myLoans", "myReservations"});
        ROLE_CARDS.put("操作员", new String[]{
                "ai:search", "ai:rules",
                "book:add", "book:list", "book:scrap", "book:edit", "book:copy",
                "borrow", "return", "myLoans", "reservation:manage"
        });
        ROLE_CARDS.put("教师", new String[]{"ai:search", "ai:rules", "borrow", "return",
                "myLoans", "myReservations", "recommend"});

        CARD_DETAIL.put("ai:search", new String[]{"AI 智能搜索", "用一句话描述需求，大模型理解语义并返回精准图书列表", "aiSearch.html", "🤖"});
        CARD_DETAIL.put("ai:rules", new String[]{"图书馆规则 · AI 助手", "运营时间、借阅与赔偿规则、座位与咖啡屋，右下角可随时问 AI", "rules.html", "📖"});
        CARD_DETAIL.put("user:query", new String[]{"用户信息查询", "多条件组合查询用户，服务端分页，可查看详情", "users.html", "🔍"});
        CARD_DETAIL.put("loan:query", new String[]{"借阅记录查询", "关键字、状态、超期、日期范围组合查询", "loanQuery.html", "📋"});
        CARD_DETAIL.put("stats", new String[]{"借阅数据统计", "按图书类型、按用户专业统计借阅次数", "stats.html", "📊"});
        CARD_DETAIL.put("book:add", new String[]{"添加书籍", "录入新图书，上传封面与相关图片，自动生成副本", "books.html?focus=add", "➕"});
        CARD_DETAIL.put("book:list", new String[]{"查看所有书籍", "浏览全部图书，支持多条件查询与图片查看", "books.html", "📚"});
        CARD_DETAIL.put("book:scrap", new String[]{"废弃图书", "副本全部归还后可废弃图书", "books.html?focus=scrap", "🗑️"});
        CARD_DETAIL.put("book:edit", new String[]{"编辑图书", "修改图书信息，替换封面、增删相关图片", "books.html?focus=edit", "✏️"});
        CARD_DETAIL.put("book:copy", new String[]{"图书副本编辑", "新增或删除图书副本，库存自动同步", "books.html?focus=copy", "🧾"});
        CARD_DETAIL.put("borrow", new String[]{"借书", "选择可借图书完成借阅；无可借副本时可预约", "borrow.html", "📖"});
        CARD_DETAIL.put("return", new String[]{"还书", "选择自己借阅中的副本完成归还", "return.html", "↩️"});
        CARD_DETAIL.put("review", new String[]{"审阅推荐图书", "审阅教师推荐的图书，通过或驳回", "review.html", "✅"});
        CARD_DETAIL.put("myLoans", new String[]{"个人借阅查询", "查看个人全部/未还/已还/超期借阅记录", "myLoans.html", "🕒"});
        CARD_DETAIL.put("recommend", new String[]{"推荐图书", "推荐图书馆没有的图书，提交审核", "recommend.html", "💡"});
        CARD_DETAIL.put("myReservations", new String[]{"我的预约", "查看预约排队状态与到书通知", "reservations.html?tab=mine", "🔔"});
        CARD_DETAIL.put("reservation:manage", new String[]{"预约记录管理", "查看全部预约，掌握到书通知情况", "reservations.html?tab=all", "📌"});
        CARD_DETAIL.put("log:query", new String[]{"操作日志", "AOP 记录的每一种操作日志，可组合查询", "logs.html", "🧷"});
    }

    /** 按用户角色生成功能卡列表 */
    public static List<Map<String, Object>> cardsOf(User user) {
        List<Map<String, Object>> cards = new ArrayList<>();
        if (user == null) {
            return cards;
        }
        String[] keys = ROLE_CARDS.get(user.getRole());
        if (keys == null) {
            return cards;
        }
        for (String key : keys) {
            if (!user.has(key)) {
                continue;
            }
            String[] detail = CARD_DETAIL.get(key);
            if (detail == null) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("permission", key);
            item.put("title", detail[0]);
            item.put("desc", detail[1]);
            item.put("url", detail[2]);
            item.put("icon", detail[3]);
            cards.add(item);
        }
        return cards;
    }
}