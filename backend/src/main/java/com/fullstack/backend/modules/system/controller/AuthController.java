package com.fullstack.backend.modules.system.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.fullstack.backend.common.vo.Result;
import com.fullstack.backend.modules.system.dto.ChangePasswordDTO;
import com.fullstack.backend.modules.system.dto.LoginDTO;
import com.fullstack.backend.modules.system.dto.RegisterDTO;
import com.fullstack.backend.modules.system.service.SysUserService;
import com.fullstack.backend.modules.system.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final SysUserService sysUserService;

    @PostMapping("/register")
    public Result<UserVO> register(@Valid @RequestBody RegisterDTO dto) {
        return Result.success(sysUserService.register(dto));
    }

    @PostMapping("/login")
    public Result<String> login(@Valid @RequestBody LoginDTO dto) {
        String token = sysUserService.login(dto);
        return Result.success(token);
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        StpUtil.logout();
        return Result.success();
    }

    @GetMapping("/info")
    public Result<UserVO> info() {
        return Result.success(sysUserService.getCurrentUser());
    }

    /** 修改密码，成功后全部会话失效，需重新登录 */
    @PostMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordDTO dto) {
        sysUserService.changePassword(dto);
        return Result.success();
    }
}
