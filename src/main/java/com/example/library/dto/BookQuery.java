package com.example.library.dto;

/**
 * 图书分页 + 多条件查询参数
 * 所有条件都可以组合使用，任一条件为空表示不限制。
 */
public class BookQuery {

    private Integer pageNum = 1;
    private Integer pageSize = 10;

    /** 通用关键字：书名 / 作者 / 类型 / 出版社 */
    private String keyword;
    private String title;
    private String author;
    private String type;
    private String publisher;
    /** 状态：正常 / 已废弃 */
    private String status;
    /** 只看有可借副本 */
    private Boolean availableOnly;

    public Integer getPageNum() {
        return pageNum;
    }

    public void setPageNum(Integer pageNum) {
        this.pageNum = pageNum;
    }

    public Integer getPageSize() {
        return pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Boolean getAvailableOnly() {
        return availableOnly;
    }

    public void setAvailableOnly(Boolean availableOnly) {
        this.availableOnly = availableOnly;
    }
}