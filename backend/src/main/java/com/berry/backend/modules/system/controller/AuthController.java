package com.berry.backend.modules.system.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.berry.backend.common.constants.ApiConstants;
import com.berry.backend.common.event.UserSessionRevokedEvent;
import com.berry.backend.common.infra.debounce.Debounce;
import com.berry.backend.common.infra.ratelimit.RateLimit;
import com.berry.backend.common.vo.Result;
import com.berry.backend.modules.system.dto.ChangePasswordDTO;
import com.berry.backend.modules.system.dto.LoginDTO;
import com.berry.backend.modules.system.dto.RegisterDTO;
import com.berry.backend.modules.system.service.SysUserService;
import com.berry.backend.modules.system.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

@Slf4j
@RestController
@RequestMapping(ApiConstants.API + "/auth")
@RequiredArgsConstructor
public class AuthController {

    private final SysUserService sysUserService;
    private final ApplicationEventPublisher eventPublisher;

    @Debounce(intervalSeconds = 1)
    @PostMapping("/register")
    @RateLimit(key = "ip", maxRequests = 10, windowSeconds = 600, message = "注册过于频繁，请稍后再试")
    public Result<UserVO> register(@Valid @RequestBody RegisterDTO dto) {
        return Result.success(sysUserService.register(dto));
    }

    @Debounce(intervalSeconds = 1)
    @PostMapping("/login")
    @RateLimit(key = "ip", maxRequests = 10, windowSeconds = 300, message = "登录尝试过于频繁，请稍后再试")
    public Result<String> login(@Valid @RequestBody LoginDTO dto) {
        String token = sysUserService.login(dto);
        return Result.success(token);
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        Long userId = StpUtil.getLoginIdAsLong();
        StpUtil.logout();
        eventPublisher.publishEvent(new UserSessionRevokedEvent(userId, "已退出登录"));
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
