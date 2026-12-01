package com.fullstack.backend.modules.system.controller;

import com.fullstack.backend.common.vo.Result;
import com.fullstack.backend.modules.system.dto.UserDTO;
import com.fullstack.backend.modules.system.service.SysUserService;
import com.fullstack.backend.modules.system.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class SysUserController {

    private final SysUserService sysUserService;

    @GetMapping("/current")
    public Result<UserVO> current() {
        return Result.success(sysUserService.getCurrentUser());
    }

    @GetMapping("/{id}")
    public Result<UserVO> getById(@PathVariable Long id) {
        return Result.success(sysUserService.findById(id));
    }

    @GetMapping("/list")
    public Result<List<UserVO>> list() {
        return Result.success(sysUserService.findAll());
    }

    @PutMapping("/{id}")
    public Result<UserVO> update(@PathVariable Long id, @Valid @RequestBody UserDTO dto) {
        return Result.success(sysUserService.update(id, dto));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        sysUserService.delete(id);
        return Result.success();
    }
}
