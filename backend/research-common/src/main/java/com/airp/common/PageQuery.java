package com.airp.common;

/**
 * 分页参数。超出范围时收敛到安全值，避免把无界查询交给数据库。
 */
public record PageQuery(long page, long size) {

    public static final long MAX_SIZE = 100;

    public PageQuery {
        if (page < 1) {
            page = 1;
        }
        if (size < 1) {
            size = 20;
        }
        if (size > MAX_SIZE) {
            size = MAX_SIZE;
        }
    }

    public long offset() {
        return (page - 1) * size;
    }
}
