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

@RestController
@RequestMapping(ApiConstants.API + "/chat")
@RequiredArgsConstructor
public class ChatMessageController {

    private final ChatMessageService chatMessageService;

    /** HTTP 兜底发送（与 WS 共用 Service） */
    @PostMapping("/message")
    public Result<MessageVO> send(@Valid @RequestBody SendMessageDTO dto) {
        return Result.success(chatMessageService.send(dto, StpUtil.getLoginIdAsLong()));
    }

    /** beforeSeq 向上翻页 / afterSeq 增量补拉，二选一；均为空取最新 */
    @GetMapping("/conversation/{code}/messages")
    public Result<List<MessageVO>> page(@PathVariable String code,
                                        @RequestParam(required = false) Long beforeSeq,
                                        @RequestParam(required = false) Long afterSeq,
                                        @RequestParam(required = false) Integer limit) {
        return Result.success(chatMessageService.page(code, beforeSeq, afterSeq, limit, StpUtil.getLoginIdAsLong()));
    }

    @PostMapping("/conversation/{code}/recall")
    public Result<Void> recall(@PathVariable String code, @Valid @RequestBody RecallDTO dto) {
        chatMessageService.recall(code, dto.getMessageCode(), StpUtil.getLoginIdAsLong());
        return Result.success();
    }

    /** 撤回增量补偿（重连后拉取 since 之后被撤回的消息 code） */
    @GetMapping("/conversation/{code}/recalled")
    public Result<List<String>> recalled(@PathVariable String code,
                                         @RequestParam(required = false)
                                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime since) {
        return Result.success(chatMessageService.recalledSince(code, since, StpUtil.getLoginIdAsLong()));
    }

    @PostMapping("/conversation/{code}/read")
    public Result<Void> reportRead(@PathVariable String code, @Valid @RequestBody ReadReportDTO dto) {
        chatMessageService.reportRead(code, dto.getReadSeq(), StpUtil.getLoginIdAsLong());
        return Result.success();
    }

    /** 关键词搜索历史消息 */
    @GetMapping("/conversation/{code}/messages/search")
    public Result<List<MessageVO>> search(@PathVariable String code,
                                          @RequestParam String keyword,
                                          @RequestParam(required = false) Integer limit) {
        return Result.success(chatMessageService.search(code, keyword, limit, StpUtil.getLoginIdAsLong()));
    }
}