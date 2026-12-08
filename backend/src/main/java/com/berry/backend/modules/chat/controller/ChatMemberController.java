package com.berry.backend.modules.chat.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.berry.backend.common.constants.ApiConstants;
import com.berry.backend.common.vo.Result;
import com.berry.backend.modules.chat.dto.AdminGrantDTO;
import com.berry.backend.modules.chat.dto.MemberAddDTO;
import com.berry.backend.modules.chat.service.ChatMemberService;
import com.berry.backend.modules.chat.vo.MemberVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

@RestController
@RequestMapping(ApiConstants.API + "/chat/conversation/{code}")
@RequiredArgsConstructor
public class ChatMemberController {

    private final ChatMemberService chatMemberService;

    @GetMapping("/members")
    public Result<List<MemberVO>> listMembers(@PathVariable String code) {
        return Result.success(chatMemberService.listMembers(code, StpUtil.getLoginIdAsLong()));
    }

    @PostMapping("/members")
    public Result<Void> addMembers(@PathVariable String code, @Valid @RequestBody MemberAddDTO dto) {
        chatMemberService.addMembers(code, dto.getUserCodes(), StpUtil.getLoginIdAsLong());
        return Result.success();
    }

    @DeleteMapping("/members/{userCode}")
    public Result<Void> kick(@PathVariable String code, @PathVariable String userCode) {
        chatMemberService.kick(code, userCode, StpUtil.getLoginIdAsLong());
        return Result.success();
    }

    @PutMapping("/admin")
    public Result<Void> setAdmin(@PathVariable String code, @Valid @RequestBody AdminGrantDTO dto) {
        chatMemberService.setAdmin(code, dto, StpUtil.getLoginIdAsLong());
        return Result.success();
    }
}