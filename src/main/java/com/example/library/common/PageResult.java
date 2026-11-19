package com.example.library.common;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/**
 * 服务端分页结果
 */
public class PageResult<T> {

    private List<T> list;
    private long total;
    private int pageNum;
    private int pageSize;
    private int pages;

    public PageResult() {
    }

    public PageResult(List<T> list, long total, int pageNum, int pageSize) {
        this.list = list;
        this.total = total;
        this.pageNum = pageNum;
        this.pageSize = pageSize;
        this.pages = pageSize <= 0 ? 0 : (int) Math.ceil((double) total / pageSize);
    }

    /** 用实体分页 + 转换函数构建分页结果 */
    public static <S, T> PageResult<T> of(Page<S> page, Function<S, T> mapper) {
        List<T> rows = page.getContent().stream().map(mapper).toList();
        return new PageResult<>(rows, page.getTotalElements(), page.getNumber() + 1, page.getSize());
    }

    /** 已经转换好的列表 + 原分页对象 */
    public static <T> PageResult<T> of(List<T> rows, Page<?> page) {
        return new PageResult<>(rows, page.getTotalElements(), page.getNumber() + 1, page.getSize());
    }

    public static <T> PageResult<T> empty(int pageNum, int pageSize) {
        return new PageResult<>(List.of(), 0, pageNum, pageSize);
    }

    public List<T> getList() {
        return list;
    }

    public void setList(List<T> list) {
        this.list = list;
    }

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }

    public int getPageNum() {
        return pageNum;
    }

    public void setPageNum(int pageNum) {
        this.pageNum = pageNum;
    }

    public int getPageSize() {
        return pageSize;
    }

    public void setPageSize(int pageSize) {
        this.pageSize = pageSize;
    }

    public int getPages() {
        return pages;
    }

    public void setPages(int pages) {
        this.pages = pages;
    }
}