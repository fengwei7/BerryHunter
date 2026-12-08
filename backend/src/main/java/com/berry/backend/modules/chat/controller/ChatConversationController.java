package com.berry.backend.modules.chat.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.berry.backend.common.constants.ApiConstants;
import com.berry.backend.common.vo.Result;
import com.berry.backend.modules.chat.dto.ChannelCreateDTO;
import com.berry.backend.modules.chat.dto.ConversationUpdateDTO;
import com.berry.backend.modules.chat.dto.GroupCreateDTO;
import com.berry.backend.modules.chat.dto.SingleConversationDTO;
import com.berry.backend.modules.chat.service.ChatConversationService;
import com.berry.backend.modules.chat.vo.ConversationVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

@RestController
@RequestMapping(ApiConstants.API + "/chat/conversation")
@RequiredArgsConstructor
public class ChatConversationController {

    private final ChatConversationService chatConversationService;

    @PostMapping("/single")
    public Result<ConversationVO> createSingle(@Valid @RequestBody SingleConversationDTO dto) {
        return Result.success(chatConversationService.createSingle(dto.getTargetUserCode(), StpUtil.getLoginIdAsLong()));
    }

    @PostMapping("/group")
    public Result<ConversationVO> createGroup(@Valid @RequestBody GroupCreateDTO dto) {
        return Result.success(chatConversationService.createGroup(dto, StpUtil.getLoginIdAsLong()));
    }

    @PostMapping("/channel")
    public Result<ConversationVO> createChannel(@Valid @RequestBody ChannelCreateDTO dto) {
        return Result.success(chatConversationService.createChannel(dto, StpUtil.getLoginIdAsLong()));
    }

    @GetMapping
    public Result<List<ConversationVO>> listMy() {
        return Result.success(chatConversationService.listMy(StpUtil.getLoginIdAsLong()));
    }

    @PutMapping("/{code}")
    public Result<ConversationVO> update(@PathVariable String code, @Valid @RequestBody ConversationUpdateDTO dto) {
        return Result.success(chatConversationService.update(code, dto, StpUtil.getLoginIdAsLong()));
    }

    @DeleteMapping("/{code}")
    public Result<Void> dissolve(@PathVariable String code) {
        chatConversationService.dissolve(code, StpUtil.getLoginIdAsLong());
        return Result.success();
    }

    @PostMapping("/{code}/quit")
    public Result<Void> quit(@PathVariable String code) {
        chatConversationService.quit(code, StpUtil.getLoginIdAsLong());
        return Result.success();
    }

    @PostMapping("/{code}/subscribe")
    public Result<ConversationVO> subscribe(@PathVariable String code,
                                            @RequestParam(required = false) String inviteCode) {
        return Result.success(chatConversationService.subscribe(code, inviteCode, StpUtil.getLoginIdAsLong()));
    }
}