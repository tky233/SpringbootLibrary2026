package com.example.library.dto;

/**
 * 智能搜索请求（POST /api/ai/search）
 */
public class AiSearchRequest {

    /** 自然语言查询，例如「适合初学者的 Python 书籍」 */
    private String query;

    private Integer pageNum = 1;
    private Integer pageSize = 10;

    /** 可选：限定图书类型 */
    private String type;

    /** 可选：只看有可借副本 */
    private Boolean availableOnly;

    /** 是否让大模型生成推荐摘要（默认是） */
    private Boolean withAnswer = Boolean.TRUE;

    public String getQuery() {
        return query;
    }

    public void setQuery(String query) {
        this.query = query;
    }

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

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Boolean getAvailableOnly() {
        return availableOnly;
    }

    public void setAvailableOnly(Boolean availableOnly) {
        this.availableOnly = availableOnly;
    }

    public Boolean getWithAnswer() {
        return withAnswer;
    }

    public void setWithAnswer(Boolean withAnswer) {
        this.withAnswer = withAnswer;
    }
}