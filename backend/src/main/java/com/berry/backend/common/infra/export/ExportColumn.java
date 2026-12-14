package com.berry.backend.common.infra.export;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.function.Function;

/**
 * 导出列定义
 *
 * @param <T> 行数据类型
 */
@Data
@AllArgsConstructor
public class ExportColumn<T> {

    /** Excel 表头名称 */
    private String header;

    /** 数据取值函数 */
    private Function<T, Object> getter;

    /** 日期格式（可选，如 yyyy-MM-dd HH:mm:ss） */
    private String dateFormat;

    public ExportColumn(String header, Function<T, Object> getter) {
        this(header, getter, null);
    }
}
