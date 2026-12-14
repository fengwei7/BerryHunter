package com.berry.backend.common.infra.export;

import java.util.List;

/**
 * 导出数据源接口：业务模块实现此接口并注册为 Spring Bean，即可接入通用导出。
 *
 * @param <T> 行数据类型
 */
public interface ExportSource<T> {

    /** 数据源名称（唯一标识，用于 URL 路由 /api/export/{name}） */
    String getName();

    /** 列定义 */
    List<ExportColumn<T>> getColumns();

    /**
     * 分批查询数据
     *
     * @param pageIndex 页码，从 0 开始
     * @param pageSize  每页大小
     * @param param     导出参数（含自定义筛选条件）
     * @return 数据列表，返回 null 或空列表表示无更多数据
     */
    List<T> queryBatch(int pageIndex, int pageSize, ExportParam param);
}
