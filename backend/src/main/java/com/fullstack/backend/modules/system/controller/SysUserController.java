package com.fullstack.backend.modules.system.controller;

import com.fullstack.backend.common.vo.Result;
import com.fullstack.backend.modules.system.dto.AssignRoleDTO;
import com.fullstack.backend.modules.system.dto.UserDTO;
import com.fullstack.backend.modules.system.service.SysUserService;
import com.fullstack.backend.modules.system.vo.RoleVO;
import com.fullstack.backend.modules.system.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class SysUserController {

    private final SysUserService sysUserService;

    @GetMapping("/{id}")
    public Result<UserVO> getById(@PathVariable Long id) {
        return Result.success(sysUserService.findById(id));
    }

    @GetMapping("/list")
    public Result<Page<UserVO>> list(@RequestParam(defaultValue = "1") int page,
                                     @RequestParam(defaultValue = "10") int size) {
        return Result.success(sysUserService.list(page, size));
    }

    @PutMapping("/{id}")
    public Result<UserVO> update(@PathVariable Long id, @Valid @RequestBody UserDTO dto) {
        return Result.success(sysUserService.update(id, dto));
    }

    /** 更新当前登录用户资料 */
    @PutMapping("/profile")
    public Result<UserVO> updateProfile(@Valid @RequestBody UserDTO dto) {
        return Result.success(sysUserService.updateProfile(dto));
    }

    /** 给用户分配角色 */
    @PostMapping("/{id}/roles")
    public Result<Void> assignRoles(@PathVariable Long id, @Valid @RequestBody AssignRoleDTO dto) {
        sysUserService.assignRoles(id, dto.getRoleIds());
        return Result.success();
    }

    /** 获取用户角色列表 */
    @GetMapping("/{id}/roles")
    public Result<List<RoleVO>> getUserRoles(@PathVariable Long id) {
        return Result.success(sysUserService.getUserRoles(id));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        sysUserService.delete(id);
        return Result.success();
    }
}
