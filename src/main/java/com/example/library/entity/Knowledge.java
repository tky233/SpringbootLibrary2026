package com.example.library.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * 知识库实体（knowledge 表）
 *
 * 一行 = 一个知识块：来源于「图书馆管理规则文档」的某一条规则。
 * embedding 列存向量（格式见 VectorCodec），用于语义召回；
 * keywords 列存人工整理的同义关键词，用于关键词召回，二者混合得到最终相关度。
 */
@Entity
@Table(name = "knowledge")
public class Knowledge extends Base {

    private static final long serialVersionUID = 1L;

    /** 知识块标题（规则名，如「逾期处罚」） */
    @Column(name = "title", length = 60)
    private String title;

    /** 知识块内容（规则原文） */
    @Column(name = "content", length = 1500)
    private String content;

    /** 同义关键词，空格分隔，命中时提升相关度 */
    @Column(name = "keywords", length = 500)
    private String keywords;

    /** 所属章节：「章节 key|章节标题」 */
    @Column(name = "section", length = 80)
    private String section;

    /** 来源：RULE（规则文档） / BOOK（图书信息，预留） */
    @Column(name = "source", length = 20)
    private String source;

    /** 向量：{space}|{v1},{v2}... */
    @JsonIgnore
    @Column(name = "embedding", columnDefinition = "TEXT")
    private String embedding;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getKeywords() {
        return keywords;
    }

    public void setKeywords(String keywords) {
        this.keywords = keywords;
    }

    public String getSection() {
        return section;
    }

    public void setSection(String section) {
        this.section = section;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getEmbedding() {
        return embedding;
    }

    public void setEmbedding(String embedding) {
        this.embedding = embedding;
    }
}