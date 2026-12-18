package com.xinyuan.cms.common;

/**
 * 分页结果。
 *
 * @param <T> 列表元素类型
 */
public class PageResult<T> {

    private java.util.List<T> list;
    private long total;
    private int page;
    private int size;

    public PageResult() {
    }

    public PageResult(java.util.List<T> list, long total, int page, int size) {
        this.list = list;
        this.total = total;
        this.page = page;
        this.size = size;
    }

    public static <T> PageResult<T> of(java.util.List<T> list, long total, int page, int size) {
        return new PageResult<>(list, total, page, size);
    }

    public java.util.List<T> getList() {
        return list;
    }

    public void setList(java.util.List<T> list) {
        this.list = list;
    }

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public int getSize() {
        return size;
    }

    public void setSize(int size) {
        this.size = size;
    }
}
