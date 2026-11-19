package com.example.library.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * 登录令牌实体
 * 前后端分离后不再依赖 Session，登录成功后签发 token，
 * 登录拦截器从请求头 Authorization / X-Token 或 token 参数中读取并校验。
 */
@Entity
@Table(name = "user_token")
public class UserToken extends Base {

    private static final long serialVersionUID = 1L;

    @Column(name = "token", length = 64, nullable = false, unique = true)
    private String token;

    @Column(name = "userId", length = 36, nullable = false)
    private String userId;

    @Column(name = "name", length = 50)
    private String name;

    @Column(name = "role", length = 20)
    private String role;

    @Column(name = "loginTime")
    private LocalDateTime loginTime;

    @Column(name = "expireTime")
    private LocalDateTime expireTime;

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public LocalDateTime getLoginTime() {
        return loginTime;
    }

    public void setLoginTime(LocalDateTime loginTime) {
        this.loginTime = loginTime;
    }

    public LocalDateTime getExpireTime() {
        return expireTime;
    }

    public void setExpireTime(LocalDateTime expireTime) {
        this.expireTime = expireTime;
    }
}