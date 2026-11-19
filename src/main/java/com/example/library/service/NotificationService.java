package com.example.library.service;

import com.example.library.common.BizException;
import com.example.library.common.PageResult;
import com.example.library.common.Paging;
import com.example.library.entity.Notification;
import com.example.library.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 站内消息服务
 *
 * 预约到书时写入 notification 表，并通过 SSE（Server-Sent Events）实时推送到前端；
 * 前端同时保留轮询（未读数量）作为兜底。
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final long SSE_TIMEOUT = 30 * 60 * 1000L;

    private final NotificationRepository notificationRepository;
    private final Map<String, List<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    /** 写入消息并实时推送 */
    @Transactional
    public Notification send(String userId, String title, String content, String type, String bizId) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setType(type);
        notification.setBizId(bizId);
        notification.setIsRead(Boolean.FALSE);
        notificationRepository.save(notification);
        push(notification);
        return notification;
    }

    /** 前端建立 SSE 连接 */
    public SseEmitter subscribe(String userId) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT);
        emitters.computeIfAbsent(userId, key -> new CopyOnWriteArrayList<>()).add(emitter);
        emitter.onCompletion(() -> remove(userId, emitter));
        emitter.onTimeout(() -> {
            remove(userId, emitter);
            emitter.complete();
        });
        emitter.onError(error -> remove(userId, emitter));
        try {
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .data(Map.of("userId", userId, "time", LocalDateTime.now().toString())));
        } catch (IOException e) {
            remove(userId, emitter);
        }
        log.info("用户 {} 建立消息推送连接，当前连接数 {}", userId, countConnections());
        return emitter;
    }

    private void push(Notification notification) {
        List<SseEmitter> list = emitters.get(notification.getUserId());
        if (list == null || list.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : list) {
            try {
                emitter.send(SseEmitter.event()
                        .name("notification")
                        .data(notification));
            } catch (Exception e) {
                remove(notification.getUserId(), emitter);
                try {
                    emitter.complete();
                } catch (Throwable ignored) {
                    // 客户端已断开，忽略
                }
            }
        }
    }

    /** 心跳，防止代理断开 SSE 连接 */
    @Scheduled(fixedDelay = 25_000L, initialDelay = 25_000L)
    public void heartbeat() {
        emitters.forEach((userId, list) -> {
            for (SseEmitter emitter : list) {
                try {
                    emitter.send(SseEmitter.event().comment("ping"));
                } catch (Exception e) {
                    remove(userId, emitter);
                }
            }
        });
    }

    private void remove(String userId, SseEmitter emitter) {
        List<SseEmitter> list = emitters.get(userId);
        if (list != null) {
            list.remove(emitter);
            if (list.isEmpty()) {
                emitters.remove(userId);
            }
        }
    }

    private int countConnections() {
        return emitters.values().stream().mapToInt(List::size).sum();
    }

    @Transactional(readOnly = true)
    public PageResult<Notification> page(String userId, Integer pageNum, Integer pageSize, Boolean onlyUnread) {
        Page<Notification> page = Boolean.TRUE.equals(onlyUnread)
                ? notificationRepository.pageUnreadByUser(userId, Paging.of(pageNum, pageSize))
                : notificationRepository.pageByUser(userId, Paging.of(pageNum, pageSize));
        return PageResult.of(page, item -> item);
    }

    @Transactional(readOnly = true)
    public long unreadCount(String userId) {
        return notificationRepository.countUnread(userId);
    }

    @Transactional(readOnly = true)
    public List<Notification> latest(String userId, int limit) {
        return notificationRepository.latestByUser(userId, Paging.of(1, limit));
    }

    @Transactional
    public void markRead(String id, String userId) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new BizException("消息不存在"));
        if (!notification.getUserId().equals(userId)) {
            throw new BizException("不能操作其他用户的消息");
        }
        notification.setIsRead(Boolean.TRUE);
        notificationRepository.save(notification);
    }

    @Transactional
    public int markAllRead(String userId) {
        return notificationRepository.markAllRead(userId, LocalDateTime.now());
    }
}