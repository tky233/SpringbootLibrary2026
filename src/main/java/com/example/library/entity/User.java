package com.example.library.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import java.time.LocalDateTime;
import java.util.Arrays;

/**
 * 用户抽象类（单表继承）
 *
 * 数据库 user 表通过 role 列区分四种角色，四种子类分别实现 hasPermission()，
 * 服务端所有接口的权限校验以及首页功能卡都由该方法决定。
 */
@Entity
@Table(name = "user")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "role", discriminatorType = DiscriminatorType.STRING, length = 20)
public abstract class User extends Base {

    private static final long serialVersionUID = 1L;

    /** 姓名（登录名） */
    @Column(name = "name", length = 255)
    private String name;

    /** 密码：不向前端输出 */
    @Column(name = "password", length = 255)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    /** 手机号 */
    @Column(name = "phone", length = 255)
    private String phone;

    /** 专业 */
    @Column(name = "major", length = 255)
    private String major;

    /** 最后一次登录时间 */
    @Column(name = "loginTime")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime loginTime;

    /**
     * 当前角色可执行的操作权限编码
     */
    public abstract String[] hasPermission();

    /**
     * 角色中文名（由子类返回，同时作为 JSON 输出字段）
     */
    public abstract String getRole();

    /** 是否拥有某个权限 */
    @Transient
    public boolean has(String permission) {
        return permission != null && Arrays.asList(hasPermission()).contains(permission);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getMajor() {
        return major;
    }

    public void setMajor(String major) {
        this.major = major;
    }

    public LocalDateTime getLoginTime() {
        return loginTime;
    }

    public void setLoginTime(LocalDateTime loginTime) {
        this.loginTime = loginTime;
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "{name='" + name + "', role='" + getRole()
                + "', major='" + major + "'}";
    }
}