package com.berry.backend.modules.chat.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.berry.backend.common.constants.ApiConstants;
import com.berry.backend.common.vo.Result;
import com.berry.backend.modules.chat.dto.ChannelCreateDTO;
import com.berry.backend.modules.chat.dto.ConversationUpdateDTO;
import com.berry.backend.modules.chat.dto.GroupCreateDTO;
import com.berry.backend.modules.chat.dto.SingleConversationDTO;
import com.berry.backend.modules.chat.service.ChatConversationService;
import com.berry.backend.modules.chat.service.ChatMemberService;
import com.berry.backend.modules.chat.vo.ConversationVO;
import com.berry.backend.modules.chat.vo.MemberVO;
import com.berry.backend.modules.chat.vo.OnlineMemberListVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

/**
 * 会话管理接口：单聊/群聊/频道创建、列表、更新、退出、解散、订阅、在线成员。
 */
@RestController
@RequestMapping(ApiConstants.API + "/chat/conversation")
@RequiredArgsConstructor
public class ChatConversationController {

    private final ChatConversationService chatConversationService;
    private final ChatMemberService chatMemberService;

    /**
     * 发起单聊。
     *
     * @param dto 目标用户 code
     */
    @PostMapping("/single")
    public Result<ConversationVO> createSingle(@Valid @RequestBody SingleConversationDTO dto) {
        return Result.success(chatConversationService.createSingle(dto.getTargetUserCode(), StpUtil.getLoginIdAsLong()));
    }

    /**
     * 创建群聊。
     *
     * @param dto 群名称、成员列表
     */
    @PostMapping("/group")
    public Result<ConversationVO> createGroup(@Valid @RequestBody GroupCreateDTO dto) {
        return Result.success(chatConversationService.createGroup(dto, StpUtil.getLoginIdAsLong()));
    }

    /**
     * 创建公开频道。
     *
     * @param dto 频道名称、描述
     */
    @PostMapping("/channel")
    public Result<ConversationVO> createChannel(@Valid @RequestBody ChannelCreateDTO dto) {
        return Result.success(chatConversationService.createChannel(dto, StpUtil.getLoginIdAsLong()));
    }

    /**
     * 获取当前用户全部会话列表。
     */
    @GetMapping
    public Result<List<ConversationVO>> listMy() {
        return Result.success(chatConversationService.listMy(StpUtil.getLoginIdAsLong()));
    }

    /**
     * 更新会话信息（名称/描述等）。
     *
     * @param code 会话 code
     * @param dto  更新字段
     */
    @PutMapping("/{code}")
    public Result<ConversationVO> update(@PathVariable String code, @Valid @RequestBody ConversationUpdateDTO dto) {
        return Result.success(chatConversationService.update(code, dto, StpUtil.getLoginIdAsLong()));
    }

    /**
     * 解散会话（仅 owner）。
     *
     * @param code 会话 code
     */
    @DeleteMapping("/{code}")
    public Result<Void> dissolve(@PathVariable String code) {
        chatConversationService.dissolve(code, StpUtil.getLoginIdAsLong());
        return Result.success();
    }

    /**
     * 退出群聊/频道。
     *
     * @param code 会话 code
     */
    @PostMapping("/{code}/quit")
    public Result<Void> quit(@PathVariable String code) {
        chatConversationService.quit(code, StpUtil.getLoginIdAsLong());
        return Result.success();
    }

    /**
     * 订阅公开频道。
     *
     * @param code       会话 code
     * @param inviteCode 邀请码（可选）
     */
    @PostMapping("/{code}/subscribe")
    public Result<ConversationVO> subscribe(@PathVariable String code,
                                            @RequestParam(required = false) String inviteCode) {
        return Result.success(chatConversationService.subscribe(code, inviteCode, StpUtil.getLoginIdAsLong()));
    }

    /**
     * 查询会话在线成员列表（含在线状态及统计）。
     *
     * @param code 会话 code
     */
    @GetMapping("/{code}/online")
    public Result<OnlineMemberListVO> onlineMembers(@PathVariable String code) {
        return Result.success(chatMemberService.listOnlineMembers(code, StpUtil.getLoginIdAsLong()));
    }
}