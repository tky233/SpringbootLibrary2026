package com.example.library.common;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * 分页参数工具：默认每页 10 条（与作业要求一致），最大 100 条
 */
public final class Paging {

    public static final int DEFAULT_PAGE_SIZE = 10;

    private Paging() {
    }

    public static Pageable of(Integer pageNum, Integer pageSize) {
        return of(pageNum, pageSize, Sort.unsorted());
    }

    public static Pageable of(Integer pageNum, Integer pageSize, Sort sort) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, 100);
        return PageRequest.of(num - 1, size, sort);
    }
}