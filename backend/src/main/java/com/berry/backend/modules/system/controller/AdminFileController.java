package com.berry.backend.modules.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.berry.backend.common.constants.ApiConstants;
import com.berry.backend.common.infra.audit.AuditLog;
import com.berry.backend.common.vo.Result;
import com.berry.backend.modules.system.service.SysFileService;
import com.berry.backend.modules.system.vo.FileVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/**
 * 文件管理接口（管理员）
 */
@RestController
@RequestMapping(ApiConstants.API + "/admin/file")
@RequiredArgsConstructor
public class AdminFileController {

    private final SysFileService sysFileService;

    @GetMapping("/list")
    @SaCheckPermission("file:view")
    public Result<Page<FileVO>> list(
            @RequestParam(required = false) String uploaderCode,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String fileName,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        LocalDate start = parseDate(startDate);
        LocalDate end = parseDate(endDate);
        return Result.success(sysFileService.list(uploaderCode, start, end, fileName, page, size));
    }

    @DeleteMapping("/{code}")
    @SaCheckPermission("file:delete")
    @AuditLog(module = "文件管理", operation = "删除文件", bizKey = "#code")
    public Result<Void> delete(@PathVariable String code) {
        sysFileService.delete(code);
        return Result.success();
    }

    private LocalDate parseDate(String dateStr) {
        if (dateStr == null || dateStr.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(dateStr);
        } catch (Exception e) {
            return null;
        }
    }
}
