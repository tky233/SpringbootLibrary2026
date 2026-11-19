package com.example.library.common;

import com.example.library.entity.User;

/**
 * 当前请求的登录用户上下文（由登录拦截器写入，AOP 日志读取）
 */
public final class UserContext {

    private static final ThreadLocal<User> USER_HOLDER = new ThreadLocal<>();
    private static final ThreadLocal<String> TOKEN_HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(User user, String token) {
        USER_HOLDER.set(user);
        TOKEN_HOLDER.set(token);
    }

    public static User get() {
        return USER_HOLDER.get();
    }

    public static String getToken() {
        return TOKEN_HOLDER.get();
    }

    public static User require() {
        User user = USER_HOLDER.get();
        if (user == null) {
            throw new BizException("登录已失效，请重新登录");
        }
        return user;
    }

    public static void clear() {
        USER_HOLDER.remove();
        TOKEN_HOLDER.remove();
    }
}