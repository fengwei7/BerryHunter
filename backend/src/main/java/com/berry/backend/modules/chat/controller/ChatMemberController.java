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

/**
 * 会话成员管理接口：成员列表、邀请、踢人、设管理员。
 */
@RestController
@RequestMapping(ApiConstants.API + "/chat/conversation/{code}")
@RequiredArgsConstructor
public class ChatMemberController {

    private final ChatMemberService chatMemberService;

    /**
     * 查询会话成员列表。
     *
     * @param code 会话 code
     */
    @GetMapping("/members")
    public Result<List<MemberVO>> listMembers(@PathVariable String code) {
        return Result.success(chatMemberService.listMembers(code, StpUtil.getLoginIdAsLong()));
    }

    /**
     * 邀请成员入群（owner/admin）。
     *
     * @param code 会话 code
     * @param dto  被邀请用户 code 列表
     */
    @PostMapping("/members")
    public Result<Void> addMembers(@PathVariable String code, @Valid @RequestBody MemberAddDTO dto) {
        chatMemberService.addMembers(code, dto.getUserCodes(), StpUtil.getLoginIdAsLong());
        return Result.success();
    }

    /**
     * 踢出成员（owner/admin）。
     *
     * @param code     会话 code
     * @param userCode 被踢用户 code
     */
    @DeleteMapping("/members/{userCode}")
    public Result<Void> kick(@PathVariable String code, @PathVariable String userCode) {
        chatMemberService.kick(code, userCode, StpUtil.getLoginIdAsLong());
        return Result.success();
    }

    /**
     * 设置/撤销管理员（仅 owner）。
     *
     * @param code 会话 code
     * @param dto  授予或撤销管理员
     */
    @PutMapping("/admin")
    public Result<Void> setAdmin(@PathVariable String code, @Valid @RequestBody AdminGrantDTO dto) {
        chatMemberService.setAdmin(code, dto, StpUtil.getLoginIdAsLong());
        return Result.success();
    }
}