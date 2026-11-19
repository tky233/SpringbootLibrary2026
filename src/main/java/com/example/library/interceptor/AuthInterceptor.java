package com.example.library.interceptor;

import com.example.library.annotation.RequirePermission;
import com.example.library.common.Result;
import com.example.library.common.UserContext;
import com.example.library.entity.User;
import com.example.library.service.TokenService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * 登录拦截器
 *
 * 1. 从请求头 Authorization: Bearer xxx / X-Token / 请求参数 token 中取出令牌；
 * 2. 令牌无效或过期返回 401，前端跳转登录页；
 * 3. 方法上标注 @RequirePermission 时校验当前用户是否拥有该权限，没有则返回 403；
 * 4. 校验通过后把用户放入 UserContext，供 Controller 和 AOP 日志使用。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(AuthInterceptor.class);

    private final TokenService tokenService;
    private final ObjectMapper objectMapper;

    public AuthInterceptor(TokenService tokenService, ObjectMapper objectMapper) {
        this.tokenService = tokenService;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if (CorsUtils.isPreFlightRequest(request)) {
            return true;
        }
        String token = resolveToken(request);
        User user = tokenService.resolve(token);
        if (user == null) {
            writeJson(response, HttpStatus.UNAUTHORIZED, Result.error("登录已失效，请重新登录"));
            return false;
        }
        UserContext.set(user, token);

        if (handler instanceof HandlerMethod method) {
            RequirePermission permission = method.getMethodAnnotation(RequirePermission.class);
            if (permission == null) {
                permission = method.getBeanType().getAnnotation(RequirePermission.class);
            }
            if (permission != null) {
                boolean allowed = Arrays.stream(permission.value()).anyMatch(user::has);
                if (!allowed) {
                    log.warn("用户 {}（{}）缺少权限 {}", user.getName(), user.getRole(),
                            String.join(",", permission.value()));
                    UserContext.clear();
                    writeJson(response, HttpStatus.FORBIDDEN,
                            Result.error("当前角色（" + user.getRole() + "）没有执行该操作的权限"));
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }

    /** 兼容三种传参方式：Authorization 头、X-Token 头、token 查询参数（SSE 使用） */
    public static String resolveToken(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.startsWith("Bearer ")) {
            return authorization.substring(7).trim();
        }
        String header = request.getHeader("X-Token");
        if (header != null && !header.isBlank()) {
            return header.trim();
        }
        String parameter = request.getParameter("token");
        return parameter == null || parameter.isBlank() ? null : parameter.trim();
    }

    private void writeJson(HttpServletResponse response, HttpStatus status, Result<?> body) throws Exception {
        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(body));
        response.getWriter().flush();
    }
}