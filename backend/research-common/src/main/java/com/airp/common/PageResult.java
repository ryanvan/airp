package com.airp.common;

import java.util.List;

/**
 * 通用分页结果。page 从 1 开始。
 */
public record PageResult<T>(long total, long page, long size, List<T> records) {

    public PageResult {
        records = records == null ? List.of() : List.copyOf(records);
    }

    public static <T> PageResult<T> of(long total, long page, long size, List<T> records) {
        return new PageResult<>(total, page, size, records);
    }
}
