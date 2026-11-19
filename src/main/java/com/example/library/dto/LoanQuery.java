package com.example.library.dto;

/**
 * 借阅记录分页 + 多条件查询参数
 */
public class LoanQuery {

    private Integer pageNum = 1;
    private Integer pageSize = 10;

    /** 关键字：用户名 / 书名 */
    private String keyword;
    /** 状态：未还 / 已还 / 超期 */
    private String status;
    /** 仅看超期 */
    private Boolean overdue;
    /** 借阅日期范围 yyyy-MM-dd */
    private String startDate;
    private String endDate;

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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Boolean getOverdue() {
        return overdue;
    }

    public void setOverdue(Boolean overdue) {
        this.overdue = overdue;
    }

    public String getStartDate() {
        return startDate;
    }

    public void setStartDate(String startDate) {
        this.startDate = startDate;
    }

    public String getEndDate() {
        return endDate;
    }

    public void setEndDate(String endDate) {
        this.endDate = endDate;
    }
}