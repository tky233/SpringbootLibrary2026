package com.example.library.service;

import com.example.library.config.LibraryProperties;
import com.example.library.entity.User;
import com.example.library.entity.UserToken;
import com.example.library.repository.UserRepository;
import com.example.library.repository.UserTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 登录令牌服务：前后端分离后不使用 Session，统一使用 Token
 */
@Service
public class TokenService {

    private static final Logger log = LoggerFactory.getLogger(TokenService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final LibraryProperties properties;

    public TokenService(UserTokenRepository tokenRepository,
                        UserRepository userRepository,
                        LibraryProperties properties) {
        this.tokenRepository = tokenRepository;
        this.userRepository = userRepository;
        this.properties = properties;
    }

    /** 登录成功后签发令牌 */
    @Transactional
    public String issue(User user) {
        String token = randomToken();
        UserToken entity = new UserToken();
        entity.setToken(token);
        entity.setUserId(user.getId());
        entity.setName(user.getName());
        entity.setRole(user.getRole());
        entity.setLoginTime(LocalDateTime.now());
        entity.setExpireTime(LocalDateTime.now().plusHours(properties.getTokenExpireHours()));
        tokenRepository.save(entity);
        return token;
    }

    /** 校验令牌并返回登录用户，无效/过期返回 null */
    @Transactional
    public User resolve(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        Optional<UserToken> optional = tokenRepository.findByToken(token);
        if (optional.isEmpty()) {
            return null;
        }
        UserToken entity = optional.get();
        if (entity.getExpireTime() != null && entity.getExpireTime().isBefore(LocalDateTime.now())) {
            tokenRepository.delete(entity);
            return null;
        }
        return userRepository.findById(entity.getUserId()).orElse(null);
    }

    /** 退出登录：删除令牌 */
    @Transactional
    public void revoke(String token) {
        if (token != null && !token.isBlank()) {
            tokenRepository.deleteByTokenValue(token);
        }
    }

    /** 每小时清理一次过期令牌 */
    @Scheduled(fixedDelay = 3_600_000L, initialDelay = 600_000L)
    @Transactional
    public void cleanExpired() {
        int removed = tokenRepository.deleteExpired(LocalDateTime.now());
        if (removed > 0) {
            log.info("清理过期登录令牌 {} 条", removed);
        }
    }

    private String randomToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        StringBuilder builder = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            builder.append(String.format("%02x", b));
        }
        return builder.toString();
    }
}