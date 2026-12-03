package com.example.library.dto;

/**
 * AI 助手对话请求（POST /api/ai/chat）
 */
public class AiChatRequest {

    /** 会话标识，前端生成并保存在 sessionStorage，用于多轮上下文 */
    private String sessionId;

    /** 用户问题 */
    private String message;

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}