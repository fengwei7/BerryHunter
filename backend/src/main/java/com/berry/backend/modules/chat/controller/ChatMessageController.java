package com.berry.backend.modules.chat.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.berry.backend.common.constants.ApiConstants;
import com.berry.backend.common.vo.Result;
import com.berry.backend.modules.chat.dto.ReadReportDTO;
import com.berry.backend.modules.chat.dto.RecallDTO;
import com.berry.backend.modules.chat.dto.SendMessageDTO;
import com.berry.backend.modules.chat.service.ChatMessageService;
import com.berry.backend.modules.chat.vo.MessageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 消息接口：发送、翻页、撤回、已读回执、搜索。
 */
@RestController
@RequestMapping(ApiConstants.API + "/chat")
@RequiredArgsConstructor
public class ChatMessageController {

    private final ChatMessageService chatMessageService;

    /**
     * 发送消息（HTTP 兜底，与 WebSocket 共用 Service）。
     *
     * @param dto 消息内容、会话 code
     */
    @PostMapping("/message")
    public Result<MessageVO> send(@Valid @RequestBody SendMessageDTO dto) {
        return Result.success(chatMessageService.send(dto, StpUtil.getLoginIdAsLong()));
    }

    /**
     * 消息翻页：beforeSeq 向上翻页、afterSeq 增量补拉，二选一；均为空取最新。
     *
     * @param code      会话 code
     * @param beforeSeq 向上翻页起始 seq
     * @param afterSeq  增量补拉起始 seq
     * @param limit     条数
     */
    @GetMapping("/conversation/{code}/messages")
    public Result<List<MessageVO>> page(@PathVariable String code,
                                        @RequestParam(required = false) Long beforeSeq,
                                        @RequestParam(required = false) Long afterSeq,
                                        @RequestParam(required = false) Integer limit) {
        return Result.success(chatMessageService.page(code, beforeSeq, afterSeq, limit, StpUtil.getLoginIdAsLong()));
    }

    /**
     * 撤回消息。
     *
     * @param code 会话 code
     * @param dto  消息 code
     */
    @PostMapping("/conversation/{code}/recall")
    public Result<Void> recall(@PathVariable String code, @Valid @RequestBody RecallDTO dto) {
        chatMessageService.recall(code, dto.getMessageCode(), StpUtil.getLoginIdAsLong());
        return Result.success();
    }

    /**
     * 撤回增量补偿：重连后拉取 since 之后被撤回的消息 code 列表。
     *
     * @param code 会话 code
     * @param since 起始时间
     */
    @GetMapping("/conversation/{code}/recalled")
    public Result<List<String>> recalled(@PathVariable String code,
                                         @RequestParam(required = false)
                                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime since) {
        return Result.success(chatMessageService.recalledSince(code, since, StpUtil.getLoginIdAsLong()));
    }

    /**
     * 上报已读 seq（用于未读数同步）。
     *
     * @param code 会话 code
     * @param dto  已读 seq
     */
    @PostMapping("/conversation/{code}/read")
    public Result<Void> reportRead(@PathVariable String code, @Valid @RequestBody ReadReportDTO dto) {
        chatMessageService.reportRead(code, dto.getReadSeq(), StpUtil.getLoginIdAsLong());
        return Result.success();
    }

    /**
     * 关键词搜索历史消息。
     *
     * @param code    会话 code
     * @param keyword 关键词
     * @param limit   条数
     */
    @GetMapping("/conversation/{code}/messages/search")
    public Result<List<MessageVO>> search(@PathVariable String code,
                                          @RequestParam String keyword,
                                          @RequestParam(required = false) Integer limit) {
        return Result.success(chatMessageService.search(code, keyword, limit, StpUtil.getLoginIdAsLong()));
    }
}