package com.berry.backend.modules.chat.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.berry.backend.common.constants.ApiConstants;
import com.berry.backend.common.vo.Result;
import com.berry.backend.modules.chat.convert.ChatConversationConvert;
import com.berry.backend.modules.chat.service.ChatConversationService;
import com.berry.backend.modules.chat.vo.ChannelSearchVO;
import com.berry.backend.modules.chat.vo.ChatUserVO;
import com.berry.backend.modules.system.repository.SysUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 聊天搜索接口：用户搜索、频道搜索。
 */
@RestController
@RequestMapping(ApiConstants.API + "/chat")
@RequiredArgsConstructor
public class ChatSearchController {

    private final SysUserRepository sysUserRepository;
    private final ChatConversationService chatConversationService;
    private final ChatConversationConvert conversationConvert;

    /**
     * 搜索用户（发起单聊或邀请入群时用）。
     *
     * @param keyword 用户名/昵称关键词
     */
    @GetMapping("/user/search")
    public Result<List<ChatUserVO>> searchUsers(@RequestParam(required = false) String keyword) {
        long me = StpUtil.getLoginIdAsLong();
        return Result.success(sysUserRepository.searchByKeyword(keyword, me, 20).stream()
                .map(conversationConvert::toUserVO)
                .collect(Collectors.toList()));
    }

    /**
     * 搜索公开频道。
     *
     * @param keyword 频道名称关键词
     */
    @GetMapping("/channel/search")
    public Result<List<ChannelSearchVO>> searchChannels(@RequestParam(required = false) String keyword) {
        return Result.success(chatConversationService.searchChannels(keyword, StpUtil.getLoginIdAsLong()));
    }
}