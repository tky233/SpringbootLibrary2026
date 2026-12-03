package com.example.library.dto;

/**
 * AI 助手回答反馈（POST /api/ai/feedback）
 */
public class AiFeedbackRequest {

    /** 会话记录 id（chat 接口返回的 logId） */
    private String logId;

    /** LIKE / DISLIKE */
    private String feedback;

    private String note;

    public String getLogId() {
        return logId;
    }

    public void setLogId(String logId) {
        this.logId = logId;
    }

    public String getFeedback() {
        return feedback;
    }

    public void setFeedback(String feedback) {
        this.feedback = feedback;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}