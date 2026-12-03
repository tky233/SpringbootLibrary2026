package com.example.library.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 图书新增 / 编辑表单（multipart 表单字段绑定）
 */
public class BookForm {

    @NotBlank(message = "请输入书名")
    private String title;

    @NotBlank(message = "请输入作者")
    private String author;

    @NotBlank(message = "请输入图书类型")
    private String type;

    @NotBlank(message = "请输入出版社")
    private String publisher;

    private Integer days;

    private Double price;

    private Integer stock;

    private String introduction;

    /** AI 生成的标签（空格或逗号分隔，可由「AI 智能分类」按钮自动填充） */
    private String tags;

    /** 存放位置（书架）；留空时按图书类型自动推导 */
    private String location;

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

    public String getIntroduction() {
        return introduction;
    }

    public void setIntroduction(String introduction) {
        this.introduction = introduction;
    }

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }
}