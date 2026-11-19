package com.example.library.controller;

import com.example.library.annotation.OpLog;
import com.example.library.common.PageResult;
import com.example.library.common.Result;
import com.example.library.common.UserContext;
import com.example.library.entity.Notification;
import com.example.library.service.NotificationService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 站内消息接口：SSE 实时推送 + 消息列表 + 未读数量
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    /**
     * SSE 推送通道。
     * EventSource 不能自定义请求头，因此登录拦截器也支持 token 查询参数。
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return notificationService.subscribe(UserContext.require().getId());
    }

    @GetMapping("/page")
    public Result<PageResult<Notification>> page(
            @RequestParam(required = false, defaultValue = "1") Integer pageNum,
            @RequestParam(required = false, defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) Boolean onlyUnread) {
        return Result.ok(notificationService.page(UserContext.require().getId(), pageNum, pageSize, onlyUnread));
    }

    @GetMapping("/latest")
    public Result<List<Notification>> latest(@RequestParam(required = false, defaultValue = "5") Integer limit) {
        return Result.ok(notificationService.latest(UserContext.require().getId(), limit));
    }

    @GetMapping("/unreadCount")
    public Result<Map<String, Object>> unreadCount() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("count", notificationService.unreadCount(UserContext.require().getId()));
        return Result.ok(map);
    }

    @PostMapping("/{id}/read")
    public Result<Void> read(@PathVariable String id) {
        notificationService.markRead(id, UserContext.require().getId());
        return Result.ok("已标记为已读", null);
    }

    @PostMapping("/readAll")
    @OpLog(module = "系统", operation = "全部消息标记已读")
    public Result<Map<String, Object>> readAll() {
        int count = notificationService.markAllRead(UserContext.require().getId());
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("count", count);
        return Result.ok("已将 " + count + " 条消息标记为已读", map);
    }
}