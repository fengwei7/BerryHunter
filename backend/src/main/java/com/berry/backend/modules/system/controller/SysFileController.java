package com.berry.backend.modules.system.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.berry.backend.common.constants.ApiConstants;
import com.berry.backend.common.vo.Result;
import com.berry.backend.modules.system.service.SysFileService;
import com.berry.backend.modules.system.vo.FileVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 通用文件上传（登录即可，各业务模块共用）
 */
@RestController
@RequestMapping(ApiConstants.API + "/file")
@RequiredArgsConstructor
public class SysFileController {

    private final SysFileService sysFileService;

    @PostMapping
    public Result<FileVO> upload(@RequestParam("file") MultipartFile file) {
        return Result.success(sysFileService.upload(file, StpUtil.getLoginIdAsLong()));
    }
}