package com.fullstack.backend.modules.system.controller;

import com.fullstack.backend.common.vo.Result;
import com.fullstack.backend.modules.system.dto.RoleDTO;
import com.fullstack.backend.modules.system.service.SysRoleService;
import com.fullstack.backend.modules.system.vo.RoleVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/role")
@RequiredArgsConstructor
public class RoleController {

    private final SysRoleService sysRoleService;

    @PostMapping
    public Result<RoleVO> create(@Valid @RequestBody RoleDTO dto) {
        return Result.success(sysRoleService.create(dto));
    }

    @PutMapping("/{id}")
    public Result<RoleVO> update(@PathVariable Long id, @Valid @RequestBody RoleDTO dto) {
        return Result.success(sysRoleService.update(id, dto));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        sysRoleService.delete(id);
        return Result.success();
    }

    @GetMapping("/{id}")
    public Result<RoleVO> getById(@PathVariable Long id) {
        return Result.success(sysRoleService.findById(id));
    }

    @GetMapping("/list")
    public Result<List<RoleVO>> list() {
        return Result.success(sysRoleService.listAll());
    }
}
