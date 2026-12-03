package com.example.library.dto;

/**
 * 新增 / 编辑图书时的 AI 自动分类请求（POST /api/ai/classify）
 */
public class AiClassifyRequest {

    private String title;
    private String author;
    private String publisher;
    private String introduction;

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

    public String getPublisher() {
        return publisher;
    }

    public void setPublisher(String publisher) {
        this.publisher = publisher;
    }

    public String getIntroduction() {
        return introduction;
    }

    public void setIntroduction(String introduction) {
        this.introduction = introduction;
    }
}