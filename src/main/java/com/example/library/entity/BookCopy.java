package com.example.library.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * 图书副本实体：一种书可以有多个副本，副本才是实际被借阅的对象
 */
@Entity
@Table(name = "bookcopy")
public class BookCopy extends Base {

    private static final long serialVersionUID = 1L;

    /** 属于哪种书 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bookId")
    @JsonIgnore
    private Book book;

    /** 借阅状态：true 已借出，false 在馆可借 */
    @Column(name = "isBorrowed")
    private Boolean isBorrowed;

    public Book getBook() {
        return book;
    }

    public void setBook(Book book) {
        this.book = book;
    }

    public Boolean getIsBorrowed() {
        return isBorrowed;
    }

    public void setIsBorrowed(Boolean borrowed) {
        isBorrowed = borrowed;
    }

    @Override
    public String toString() {
        return "BookCopy{id='" + getId() + "', isBorrowed=" + isBorrowed + '}';
    }
}