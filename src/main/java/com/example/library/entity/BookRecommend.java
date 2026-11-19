package com.example.library.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * 推荐图书实体（教师推荐、管理员审阅）
 */
@Entity
@Table(name = "bookrecommend")
public class BookRecommend extends Base {

    private static final long serialVersionUID = 1L;

    /** 推荐人 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "userId")
    @JsonIgnore
    private User user;

    /** 书名 */
    @Column(name = "bookName", length = 20)
    private String bookName;

    /** 作者 */
    @Column(name = "author", length = 20)
    private String author;

    /** 出版社 */
    @Column(name = "publisher", length = 25)
    private String publisher;

    /** 价格 */
    @Column(name = "price")
    private Double price;

    /** 状态：待审核 / 已通过 / 已驳回 */
    @Column(name = "status", length = 5)
    private String status;

    /** 驳回理由 */
    @Column(name = "reason", length = 100)
    private String reason;

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getBookName() {
        return bookName;
    }

    public void setBookName(String bookName) {
        this.bookName = bookName;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getPublisher() {
        return publisher;
    }

    public void setPublisher(String publisher) {
        this.publisher = publisher;
    }

    public Double getPrice() {
        return price;
    }

    public void setPrice(Double price) {
        this.price = price;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}