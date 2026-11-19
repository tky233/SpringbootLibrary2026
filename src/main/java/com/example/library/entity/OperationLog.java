package com.example.library.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * AOP 操作日志实体
 */
@Entity
@Table(name = "operationlog")
public class OperationLog extends Base {

    private static final long serialVersionUID = 1L;

    /** 模块 */
    @Column(name = "module", length = 30)
    private String module;

    /** 操作名称 */
    @Column(name = "operation", length = 50)
    private String operation;

    /** 目标方法（类名.方法名） */
    @Column(name = "method", length = 200)
    private String method;

    /** 操作人 id */
    @Column(name = "userId", length = 36)
    private String userId;

    /** 操作人姓名 */
    @Column(name = "username", length = 50)
    private String username;

    /** 操作人角色 */
    @Column(name = "role", length = 20)
    private String role;

    /** 请求参数（已脱敏，超长截断） */
    @Column(name = "params", columnDefinition = "TEXT")
    private String params;

    /** 结果：成功 / 失败 */
    @Column(name = "result", length = 10)
    private String result;

    /** 失败原因 */
    @Column(name = "errorMsg", length = 500)
    private String errorMsg;

    /** 客户端 IP */
    @Column(name = "ip", length = 64)
    private String ip;

    /** 耗时（毫秒） */
    @Column(name = "costMs")
    private Long costMs;

    public String getModule() {
        return module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public String getOperation() {
        return operation;
    }

    public void setOperation(String operation) {
        this.operation = operation;
    }

    public String getMethod() {
        return method;
    }

    public void setMethod(String method) {
        this.method = method;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getParams() {
        return params;
    }

    public void setParams(String params) {
        this.params = params;
    }

    public String getResult() {
        return result;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public String getErrorMsg() {
        return errorMsg;
    }

    public void setErrorMsg(String errorMsg) {
        this.errorMsg = errorMsg;
    }

    public String getIp() {
        return ip;
    }

    public void setIp(String ip) {
        this.ip = ip;
    }

    public Long getCostMs() {
        return costMs;
    }

    public void setCostMs(Long costMs) {
        this.costMs = costMs;
    }
}