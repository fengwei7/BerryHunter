package com.berry.backend.common.infra.export;

import lombok.Data;

import java.util.Map;

/**
 * 通用导出参数
 */
@Data
public class ExportParam {

    /** 自定义文件名（不含扩展名） */
    private String fileName;

    /** Sheet 名称 */
    private String sheetName;

    /** 各数据源自定义筛选条件 */
    private Map<String, String> filters;
}
