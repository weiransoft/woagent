package com.weiransoft.woagent.common.models;

import java.io.Serializable;
import java.util.List;

/**
 * 分页响应模型
 */
public class PageResponse<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private long total;
    private int page;
    private int size;
    private int pages;
    private List<T> list;

    /**
     * 构造方法
     */
    public PageResponse() {
    }

    /**
     * 构造方法
     * @param total 总记录数
     * @param page 当前页码
     * @param size 每页大小
     * @param list 数据列表
     */
    public PageResponse(long total, int page, int size, List<T> list) {
        this.total = total;
        this.page = page;
        this.size = size;
        this.pages = (int) Math.ceil((double) total / size);
        this.list = list;
    }

    /**
     * 创建分页响应
     * @param total 总记录数
     * @param page 当前页码
     * @param size 每页大小
     * @param list 数据列表
     * @param <T> 数据类型
     * @return 分页响应
     */
    public static <T> PageResponse<T> of(long total, int page, int size, List<T> list) {
        return new PageResponse<>(total, page, size, list);
    }

    /**
     * 获取总记录数
     * @return 总记录数
     */
    public long getTotal() {
        return total;
    }

    /**
     * 设置总记录数
     * @param total 总记录数
     */
    public void setTotal(long total) {
        this.total = total;
        this.pages = (int) Math.ceil((double) total / size);
    }

    /**
     * 获取当前页码
     * @return 当前页码
     */
    public int getPage() {
        return page;
    }

    /**
     * 设置当前页码
     * @param page 当前页码
     */
    public void setPage(int page) {
        this.page = page;
    }

    /**
     * 获取每页大小
     * @return 每页大小
     */
    public int getSize() {
        return size;
    }

    /**
     * 设置每页大小
     * @param size 每页大小
     */
    public void setSize(int size) {
        this.size = size;
        this.pages = (int) Math.ceil((double) total / size);
    }

    /**
     * 获取总页数
     * @return 总页数
     */
    public int getPages() {
        return pages;
    }

    /**
     * 获取数据列表
     * @return 数据列表
     */
    public List<T> getList() {
        return list;
    }

    /**
     * 设置数据列表
     * @param list 数据列表
     */
    public void setList(List<T> list) {
        this.list = list;
    }
}