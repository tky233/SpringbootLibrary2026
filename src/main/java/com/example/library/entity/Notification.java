package com.example.library.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * 站内消息实体（预约到书通知等）
 */
@Entity
@Table(name = "notification")
public class Notification extends Base {

    private static final long serialVersionUID = 1L;

    public static final String TYPE_RESERVATION = "RESERVATION";
    public static final String TYPE_SYSTEM = "SYSTEM";

    /** 接收用户 */
    @Column(name = "userId", length = 36, nullable = false)
    private String userId;

    /** 标题 */
    @Column(name = "title", length = 100, nullable = false)
    private String title;

    /** 内容 */
    @Column(name = "content", length = 500, nullable = false)
    private String content;

    /** 类型：RESERVATION / SYSTEM */
    @Column(name = "type", length = 20)
    private String type = TYPE_SYSTEM;

    /** 关联业务 id（如预约 id） */
    @Column(name = "bizId", length = 36)
    private String bizId;

    /** 是否已读 */
    @Column(name = "isRead")
    private Boolean isRead = Boolean.FALSE;

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getBizId() {
        return bizId;
    }

    public void setBizId(String bizId) {
        this.bizId = bizId;
    }

    public Boolean getIsRead() {
        return isRead;
    }

    public void setIsRead(Boolean read) {
        isRead = read;
    }
}