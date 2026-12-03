package com.example.library.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * AI 助手会话日志（ai_chatlog 表）
 *
 * 记录每一次问答：问题、回答、命中的资料、相关度、是否走大模型、耗时、用户反馈。
 * 作用有三：
 *  1. 答案可追溯（老师 / 助教可以核对 AI 是否按规则回答）；
 *  2. 统计「无资料兜底率」「平均相关度」，为持续优化准确性提供数据；
 *  3. 收集点踩样本，用于补充同义词与规则文档。
 */
@Entity
@Table(name = "ai_chatlog")
public class AiChatLog extends Base {

    private static final long serialVersionUID = 1L;

    /** 会话标识（前端生成，用于多轮上下文） */
    @Column(name = "sessionId", length = 64)
    private String sessionId;

    /** 提问用户 id */
    @Column(name = "userId", length = 36)
    private String userId;

    /** 提问用户姓名 */
    @Column(name = "username", length = 50)
    private String username;

    /** 提问用户角色 */
    @Column(name = "role", length = 20)
    private String role;

    /** 用户问题 */
    @Column(name = "question", length = 500)
    private String question;

    /** AI 回答 */
    @Column(name = "answer", length = 2000)
    private String answer;

    /** 意图：BOOK / RULE / CHAT / UNKNOWN */
    @Column(name = "intent", length = 20)
    private String intent;

    /** 是否基于资料回答（false 表示走了兜底话术） */
    @Column(name = "grounded")
    private Boolean grounded;

    /** 是否由大模型生成回答 */
    @Column(name = "usedAi")
    private Boolean usedAi;

    /** 运行模式描述 */
    @Column(name = "mode", length = 80)
    private String mode;

    /** 最高相关度 */
    @Column(name = "topScore")
    private Double topScore;

    /** 命中的资料（标题 + 相关度，JSON 文本） */
    @Column(name = "sources", length = 1500)
    private String sources;

    /** 回答耗时（毫秒） */
    @Column(name = "costMs")
    private Long costMs;

    /** 用户反馈：LIKE / DISLIKE */
    @Column(name = "feedback", length = 20)
    private String feedback;

    /** 反馈备注 */
    @Column(name = "feedbackNote", length = 300)
    private String feedbackNote;

    /** 提问时间（冗余，便于按时间排序统计） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Column(name = "askTime")
    private LocalDateTime askTime;

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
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

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public String getIntent() {
        return intent;
    }

    public void setIntent(String intent) {
        this.intent = intent;
    }

    public Boolean getGrounded() {
        return grounded;
    }

    public void setGrounded(Boolean grounded) {
        this.grounded = grounded;
    }

    public Boolean getUsedAi() {
        return usedAi;
    }

    public void setUsedAi(Boolean usedAi) {
        this.usedAi = usedAi;
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public Double getTopScore() {
        return topScore;
    }

    public void setTopScore(Double topScore) {
        this.topScore = topScore;
    }

    public String getSources() {
        return sources;
    }

    public void setSources(String sources) {
        this.sources = sources;
    }

    public Long getCostMs() {
        return costMs;
    }

    public void setCostMs(Long costMs) {
        this.costMs = costMs;
    }

    public String getFeedback() {
        return feedback;
    }

    public void setFeedback(String feedback) {
        this.feedback = feedback;
    }

    public String getFeedbackNote() {
        return feedbackNote;
    }

    public void setFeedbackNote(String feedbackNote) {
        this.feedbackNote = feedbackNote;
    }

    public LocalDateTime getAskTime() {
        return askTime;
    }

    public void setAskTime(LocalDateTime askTime) {
        this.askTime = askTime;
    }
}