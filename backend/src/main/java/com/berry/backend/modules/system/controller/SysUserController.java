package com.berry.backend.modules.system.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.berry.backend.common.constants.ApiConstants;
import com.berry.backend.common.infra.audit.AuditLog;
import com.berry.backend.common.vo.Result;
import com.berry.backend.modules.system.dto.AssignRoleDTO;
import com.berry.backend.modules.system.dto.RegisterDTO;
import com.berry.backend.modules.system.dto.UserDTO;
import com.berry.backend.modules.system.service.SysUserService;
import com.berry.backend.modules.system.vo.RoleVO;
import com.berry.backend.modules.system.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;

@Slf4j
@RestController
@RequestMapping(ApiConstants.API + "/user")
@RequiredArgsConstructor
public class SysUserController {

    private final SysUserService sysUserService;

    @PostMapping
    @SaCheckPermission("user:create")
    @AuditLog(module = "用户管理", operation = "创建用户", bizKey = "#dto.username")
    public Result<UserVO> create(@Valid @RequestBody RegisterDTO dto) {
        return Result.success(sysUserService.register(dto));
    }

    @GetMapping("/{code}")
    @SaCheckPermission("user:view")
    public Result<UserVO> getByCode(@PathVariable String code) {
        return Result.success(sysUserService.findByCode(code));
    }

    @GetMapping("/list")
    @SaCheckPermission("user:view")
    public Result<Page<UserVO>> list(@RequestParam(defaultValue = "1") int page,
                                     @RequestParam(defaultValue = "10") int size) {
        return Result.success(sysUserService.list(page, size));
    }

    @PutMapping("/{code}")
    @SaCheckPermission("user:update")
    @AuditLog(module = "用户管理", operation = "修改用户", bizKey = "#code")
    public Result<UserVO> update(@PathVariable String code, @Valid @RequestBody UserDTO dto) {
        return Result.success(sysUserService.update(code, dto));
    }

    /** 更新当前登录用户资料（任何登录用户均可修改自己的资料） */
    @PutMapping("/profile")
    @SaCheckLogin
    public Result<UserVO> updateProfile(@Valid @RequestBody UserDTO dto) {
        return Result.success(sysUserService.updateProfile(dto));
    }

    /** 给用户分配角色（独立权限，仅管理员，防止普通用户自我提权） */
    @PostMapping("/{code}/roles")
    @SaCheckPermission("user:assign")
    @AuditLog(module = "用户管理", operation = "分配角色", bizKey = "#code")
    public Result<Void> assignRoles(@PathVariable String code, @Valid @RequestBody AssignRoleDTO dto) {
        sysUserService.assignRoles(code, dto.getRoleCodes());
        return Result.success();
    }

    /** 获取用户角色列表 */
    @GetMapping("/{code}/roles")
    @SaCheckPermission("user:view")
    public Result<List<RoleVO>> getUserRoles(@PathVariable String code) {
        return Result.success(sysUserService.getUserRoles(code));
    }

    @DeleteMapping("/{code}")
    @SaCheckPermission("user:delete")
    @AuditLog(module = "用户管理", operation = "删除用户", bizKey = "#code")
    public Result<Void> delete(@PathVariable String code) {
        sysUserService.delete(code);
        return Result.success();
    }
}
