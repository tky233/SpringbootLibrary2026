package com.example.library.controller;

import com.example.library.annotation.OpLog;
import com.example.library.common.Result;
import com.example.library.dto.LoginRequest;
import com.example.library.dto.LoginResult;
import com.example.library.dto.RegisterRequest;
import com.example.library.dto.UserInfo;
import com.example.library.service.AuthService;
import com.example.library.service.CaptchaService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口：验证码、登录、注册、退出、当前用户
 * 这些接口不需要登录（验证码/登录/注册），其余由登录拦截器校验 Token。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final CaptchaService captchaService;

    public AuthController(AuthService authService, CaptchaService captchaService) {
        this.authService = authService;
        this.captchaService = captchaService;
    }

    /** 图片验证码：返回 captchaId 与 base64 图片（前后端分离不依赖 Session） */
    @GetMapping("/captcha")
    public Result<CaptchaService.CaptchaResponse> captcha() {
        return Result.ok(captchaService.create());
    }

    @PostMapping("/login")
    @OpLog(module = "用户", operation = "登录")
    public Result<LoginResult> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok("登录成功", authService.login(request));
    }

    @PostMapping("/register")
    @OpLog(module = "用户", operation = "注册")
    public Result<UserInfo> register(@Valid @RequestBody RegisterRequest request) {
        return Result.ok("注册成功，请登录", authService.register(request));
    }

    @PostMapping("/logout")
    @OpLog(module = "用户", operation = "退出登录")
    public Result<Void> logout() {
        authService.logout();
        return Result.ok("已退出登录", null);
    }

    @GetMapping("/me")
    public Result<UserInfo> me() {
        return Result.ok(authService.me());
    }
}