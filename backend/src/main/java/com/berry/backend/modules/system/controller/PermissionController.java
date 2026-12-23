package com.berry.backend.modules.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.berry.backend.common.constants.ApiConstants;
import com.berry.backend.common.infra.audit.AuditLog;
import com.berry.backend.common.vo.Result;
import com.berry.backend.modules.system.dto.PermissionDTO;
import com.berry.backend.modules.system.service.SysPermissionService;
import com.berry.backend.modules.system.vo.PermissionVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;

@Slf4j
@RestController
@RequestMapping(ApiConstants.API + "/permission")
@RequiredArgsConstructor
public class PermissionController {

    private final SysPermissionService sysPermissionService;

    @PostMapping
    @SaCheckPermission("permission:create")
    @AuditLog(module = "权限管理", operation = "创建权限", bizKey = "#dto.code")
    public Result<PermissionVO> create(@Valid @RequestBody PermissionDTO dto) {
        return Result.success(sysPermissionService.create(dto));
    }

    @PutMapping("/{code}")
    @SaCheckPermission("permission:update")
    @AuditLog(module = "权限管理", operation = "修改权限", bizKey = "#code")
    public Result<PermissionVO> update(@PathVariable String code, @Valid @RequestBody PermissionDTO dto) {
        return Result.success(sysPermissionService.update(code, dto));
    }

    @DeleteMapping("/{code}")
    @SaCheckPermission("permission:delete")
    @AuditLog(module = "权限管理", operation = "删除权限", bizKey = "#code")
    public Result<Void> delete(@PathVariable String code) {
        sysPermissionService.delete(code);
        return Result.success();
    }

    @GetMapping("/{code}")
    @SaCheckPermission("permission:view")
    public Result<PermissionVO> getByCode(@PathVariable String code) {
        return Result.success(sysPermissionService.findByCode(code));
    }

    @GetMapping("/list")
    @SaCheckPermission("permission:view")
    public Result<List<PermissionVO>> list() {
        return Result.success(sysPermissionService.listAll());
    }
}
