package com.berry.backend.modules.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.berry.backend.common.constants.ApiConstants;
import com.berry.backend.common.vo.Result;
import com.berry.backend.modules.system.service.OnlineUserQueryService;
import com.berry.backend.modules.system.vo.OnlineUserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 在线用户统计接口
 */
@RestController
@RequestMapping(ApiConstants.API + "/online")
@RequiredArgsConstructor
public class OnlineUserController {

    private final OnlineUserQueryService onlineUserQueryService;

    @GetMapping("/count")
    @SaCheckPermission("online:view")
    public Result<Integer> count() {
        return Result.success(onlineUserQueryService.count());
    }

    @GetMapping("/users")
    @SaCheckPermission("online:view")
    public Result<List<OnlineUserVO>> list(
            @RequestParam(required = false) String keyword) {
        return Result.success(onlineUserQueryService.list(keyword));
    }
}
