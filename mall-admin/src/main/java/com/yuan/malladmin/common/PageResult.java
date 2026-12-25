package com.yuan.malladmin.common;

import java.util.List;

public class PageResult<T> {
    private final long total;
    private final int pageNum;
    private final int pageSize;
    private final List<T> list;

    public PageResult(long total, int pageNum, int pageSize, List<T> list) {
        this.total = total;
        this.pageNum = pageNum;
        this.pageSize = pageSize;
        this.list = list;
    }

    public long getTotal() {
        return total;
    }
    public int getPageNum() {
        return pageNum;
    }
    public int getPageSize() {
        return pageSize;
    }
    public List<T> getList() {
        return list;
    }
}