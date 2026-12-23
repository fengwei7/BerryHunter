package com.berry.backend.common.infra.export;

import cn.hutool.poi.excel.ExcelUtil;
import cn.hutool.poi.excel.ExcelWriter;
import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.common.exception.CommonErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 通用导出执行器：分批查询 + 流式写入，防止大数据量内存溢出。
 */
@Slf4j
@Component
public class ExportExecutor {

    @Value("${berry.export.max-rows:10000}")
    private int maxRows;

    public <T> void execute(ExportSource<T> source, ExportParam param, HttpServletResponse response) {
        String fileName = (param.getFileName() != null && !param.getFileName().isEmpty())
                ? param.getFileName() : source.getName();
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename=" + fileName + ".xlsx");

        ExcelWriter writer = ExcelUtil.getWriter(true);
        String sheetName = param.getSheetName() != null ? param.getSheetName() : "Sheet1";
        writer.renameSheet(sheetName);

        List<ExportColumn<T>> columns = source.getColumns();
        // 写入表头
        for (int i = 0; i < columns.size(); i++) {
            writer.writeCellValue(i, 0, columns.get(i).getHeader());
        }

        int pageSize = 500;
        int totalRows = 0;
        int rowIndex = 1;
        while (totalRows < maxRows) {
            List<T> batch = source.queryBatch(totalRows / pageSize, pageSize, param);
            if (batch == null || batch.isEmpty()) {
                break;
            }
            for (T item : batch) {
                for (int col = 0; col < columns.size(); col++) {
                    Object val = columns.get(col).getGetter().apply(item);
                    if (val instanceof LocalDateTime && columns.get(col).getDateFormat() != null) {
                        val = ((LocalDateTime) val).format(
                                DateTimeFormatter.ofPattern(columns.get(col).getDateFormat()));
                    }
                    writer.writeCellValue(col, rowIndex, val);
                }
                rowIndex++;
            }
            totalRows += batch.size();
            if (batch.size() < pageSize) {
                break;
            }
        }

        try (ServletOutputStream out = response.getOutputStream()) {
            writer.flush(out, true);
        } catch (IOException e) {
            log.error("导出文件写入响应流失败", e);
            throw new BusinessException(CommonErrorCode.EXPORT_FAILED);
        } finally {
            writer.close();
        }
    }
}
