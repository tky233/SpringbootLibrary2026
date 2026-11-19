package com.example.library.dto;

/**
 * 预约记录分页查询参数
 */
public class ReservationQuery {

    private Integer pageNum = 1;
    private Integer pageSize = 10;

    /** 状态：等待中 / 已通知 / 已完成 / 已取消 */
    private String status;
    /** 关键字：书名 / 用户名 */
    private String keyword;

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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }
}