package com.berry.backend.common.infra.export;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.berry.backend.common.constants.ApiConstants;
import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.common.exception.CommonErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletResponse;
import java.util.List;

/**
 * 通用数据导出统一入口
 * <p>
 * 业务模块只需实现 {@link ExportSource} 接口并注册为 Spring Bean，
 * 即可通过 /api/export/{sourceName} 导出 Excel。
 */
@RestController
@RequestMapping(ApiConstants.API + "/export")
@RequiredArgsConstructor
public class ExportController {

    private final ExportExecutor exportExecutor;
    private final List<ExportSource<?>> exportSources;

    @GetMapping("/{sourceName}")
    @SaCheckPermission("export:execute")
    public void export(@PathVariable String sourceName,
                       ExportParam param,
                       HttpServletResponse response) {
        ExportSource<?> source = exportSources.stream()
                .filter(s -> s.getName().equals(sourceName))
                .findFirst()
                .orElseThrow(() -> new BusinessException(CommonErrorCode.EXPORT_SOURCE_NOT_FOUND, sourceName));
        exportExecutor.execute(source, param, response);
    }
}
