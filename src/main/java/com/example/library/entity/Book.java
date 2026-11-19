package com.example.library.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.util.List;

/**
 * 图书实体（对应数据库 book 表）
 *
 * 不映射数据库中预留的 embedding / tags 列（与业务无关），
 * 其余列与作业二的实体保持一致。
 */
@Entity
@Table(name = "book")
public class Book extends Base {

    private static final long serialVersionUID = 1L;

    /** 书名 */
    @Column(name = "title", length = 30)
    private String title;

    /** 作者 */
    @Column(name = "author", length = 30)
    private String author;

    /** 类型：计算机、文学、历史、经济、哲学、艺术、教育、古典文学、编程语言... */
    @Column(name = "type", length = 10)
    private String type;

    /** 出版社 */
    @Column(name = "publisher", length = 20)
    private String publisher;

    /** 还书期限（天） */
    @Column(name = "days")
    private Integer days;

    /** 价格 */
    @Column(name = "price")
    private Double price;

    /** 库存（当前可借出的副本数量） */
    @Column(name = "stock")
    private Integer stock;

    /** 状态：正常 / 已废弃 */
    @Column(name = "status", length = 5)
    private String status;

    /** 图书简介 */
    @Column(name = "introduction", length = 512)
    private String introduction;

    /** 副本集合：仅用于领域模型，不参与 JSON 输出 */
    @OneToMany(mappedBy = "book", fetch = FetchType.LAZY)
    @JsonIgnore
    private List<BookCopy> bookCopies;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getPublisher() {
        return publisher;
    }

    public void setPublisher(String publisher) {
        this.publisher = publisher;
    }

    public Integer getDays() {
        return days;
    }

    public void setDays(Integer days) {
        this.days = days;
    }

    public Double getPrice() {
        return price;
    }

    public void setPrice(Double price) {
        this.price = price;
    }

    public Integer getStock() {
        return stock;
    }

    public void setStock(Integer stock) {
        this.stock = stock;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getIntroduction() {
        return introduction;
    }

    public void setIntroduction(String introduction) {
        this.introduction = introduction;
    }

    public List<BookCopy> getBookCopies() {
        return bookCopies;
    }

    public void setBookCopies(List<BookCopy> bookCopies) {
        this.bookCopies = bookCopies;
    }

    @Override
    public String toString() {
        return "Book{title='" + title + "', author='" + author + "', stock=" + stock + ", status='" + status + "'}";
    }
}