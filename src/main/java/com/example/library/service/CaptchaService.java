package com.example.library.service;

import com.example.library.common.BizException;
import com.example.library.util.CaptchaUtil;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 验证码服务：验证码保存在服务端内存中，带 5 分钟有效期。
 * 前后端分离时不能依赖 Session，因此通过 captchaId 关联。
 */
@Service
public class CaptchaService {

    private static final int EXPIRE_MINUTES = 5;

    private final Map<String, Entry> cache = new ConcurrentHashMap<>();

    public CaptchaResponse create() {
        String code = CaptchaUtil.randomCode(4);
        String captchaId = UUID.randomUUID().toString();
        cache.put(captchaId, new Entry(code, LocalDateTime.now().plusMinutes(EXPIRE_MINUTES)));
        try {
            String base64 = Base64.getEncoder().encodeToString(CaptchaUtil.png(code));
            return new CaptchaResponse(captchaId, "data:image/png;base64," + base64);
        } catch (IOException e) {
            throw new BizException("验证码生成失败，请重试", e);
        }
    }

    /** 校验后立即失效，防止重复使用 */
    public void verify(String captchaId, String code) {
        if (captchaId == null || captchaId.isBlank() || code == null || code.isBlank()) {
            throw new BizException("请输入验证码");
        }
        Entry entry = cache.remove(captchaId);
        if (entry == null) {
            throw new BizException("验证码已失效，请点击图片刷新");
        }
        if (entry.expireTime().isBefore(LocalDateTime.now())) {
            throw new BizException("验证码已过期，请点击图片刷新");
        }
        if (!entry.code().equalsIgnoreCase(code.trim())) {
            throw new BizException("验证码不正确");
        }
    }

    @Scheduled(fixedDelay = 600_000L)
    public void cleanExpired() {
        LocalDateTime now = LocalDateTime.now();
        cache.entrySet().removeIf(item -> item.getValue().expireTime().isBefore(now));
    }

    public record CaptchaResponse(String captchaId, String image) {
    }

    private record Entry(String code, LocalDateTime expireTime) {
    }
}