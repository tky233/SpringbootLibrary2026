package com.example.library.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * 图书预约实体
 *
 * 当某本图书 stock = 0（没有可借副本）时，用户可以预约；
 * 有副本归还后，系统把排队最靠前的预约状态改为「已通知」，
 * 同时写入 notification 表并通过 SSE 推送到前端。
 */
@Entity
@Table(name = "reservation")
public class Reservation extends Base {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_WAITING = "等待中";
    public static final String STATUS_NOTIFIED = "已通知";
    public static final String STATUS_FINISHED = "已完成";
    public static final String STATUS_CANCELED = "已取消";

    /** 预约用户 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "userId", nullable = false)
    @JsonIgnore
    private User user;

    /** 预约图书 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bookId", nullable = false)
    @JsonIgnore
    private Book book;

    /** 状态：等待中 / 已通知 / 已完成 / 已取消 */
    @Column(name = "status", length = 10, nullable = false)
    private String status = STATUS_WAITING;

    /** 排队序号 */
    @Column(name = "queueNo")
    private Integer queueNo;

    /** 通知时间 */
    @Column(name = "notifyTime")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime notifyTime;

    /** 完成 / 取消时间 */
    @Column(name = "finishTime")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime finishTime;

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Book getBook() {
        return book;
    }

    public void setBook(Book book) {
        this.book = book;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getQueueNo() {
        return queueNo;
    }

    public void setQueueNo(Integer queueNo) {
        this.queueNo = queueNo;
    }

    public LocalDateTime getNotifyTime() {
        return notifyTime;
    }

    public void setNotifyTime(LocalDateTime notifyTime) {
        this.notifyTime = notifyTime;
    }

    public LocalDateTime getFinishTime() {
        return finishTime;
    }

    public void setFinishTime(LocalDateTime finishTime) {
        this.finishTime = finishTime;
    }
}