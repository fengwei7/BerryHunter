package com.berry.backend.modules.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.berry.backend.common.constants.ApiConstants;
import com.berry.backend.common.infra.audit.AuditLog;
import com.berry.backend.common.vo.Result;
import com.berry.backend.modules.system.dto.RoleDTO;
import com.berry.backend.modules.system.service.SysRoleService;
import com.berry.backend.modules.system.vo.RoleVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;

@Slf4j
@RestController
@RequestMapping(ApiConstants.API + "/role")
@RequiredArgsConstructor
public class RoleController {

    private final SysRoleService sysRoleService;

    @PostMapping
    @SaCheckPermission("role:create")
    @AuditLog(module = "角色管理", operation = "创建角色", bizKey = "#dto.code")
    public Result<RoleVO> create(@Valid @RequestBody RoleDTO dto) {
        return Result.success(sysRoleService.create(dto));
    }

    @PutMapping("/{code}")
    @SaCheckPermission("role:update")
    @AuditLog(module = "角色管理", operation = "修改角色", bizKey = "#code")
    public Result<RoleVO> update(@PathVariable String code, @Valid @RequestBody RoleDTO dto) {
        return Result.success(sysRoleService.update(code, dto));
    }

    @DeleteMapping("/{code}")
    @SaCheckPermission("role:delete")
    @AuditLog(module = "角色管理", operation = "删除角色", bizKey = "#code")
    public Result<Void> delete(@PathVariable String code) {
        sysRoleService.delete(code);
        return Result.success();
    }

    @GetMapping("/{code}")
    @SaCheckPermission("role:view")
    public Result<RoleVO> getByCode(@PathVariable String code) {
        return Result.success(sysRoleService.findByCode(code));
    }

    @GetMapping("/list")
    @SaCheckPermission("role:view")
    public Result<List<RoleVO>> list() {
        return Result.success(sysRoleService.listAll());
    }
}
