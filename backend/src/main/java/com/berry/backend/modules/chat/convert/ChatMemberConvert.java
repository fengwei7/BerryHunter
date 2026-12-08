package com.berry.backend.modules.chat.convert;

import com.berry.backend.modules.chat.entity.ChatConversationMember;
import com.berry.backend.modules.chat.vo.MemberVO;
import com.berry.backend.modules.system.entity.SysUser;
import com.berry.backend.modules.system.repository.SysUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 成员 VO 组装（拥有者排前，对外仅暴露 userCode）
 */
@Component
@RequiredArgsConstructor
public class ChatMemberConvert {

    private final SysUserRepository sysUserRepository;

    public List<MemberVO> toVOList(List<ChatConversationMember> members) {
        if (members == null || members.isEmpty()) {
            return new ArrayList<>();
        }
        List<Long> userIds = members.stream()
                .map(ChatConversationMember::getUserId)
                .collect(Collectors.toList());
        Map<Long, SysUser> users = sysUserRepository.findByIds(userIds).stream()
                .collect(Collectors.toMap(SysUser::getId, Function.identity()));

        List<MemberVO> result = new ArrayList<>(members.size());
        for (ChatConversationMember member : members) {
            MemberVO vo = new MemberVO();
            vo.setRole(member.getRole() != null ? member.getRole().getValue() : null);
            vo.setLastReadSeq(member.getLastReadSeq());
            SysUser user = users.get(member.getUserId());
            if (user != null) {
                vo.setUserCode(user.getCode());
                vo.setUsername(user.getUsername());
                vo.setNickname(user.getNickname());
                vo.setAvatar(user.getAvatar());
            }
            result.add(vo);
        }
        result.sort(Comparator.comparing(MemberVO::getRole, Comparator.reverseOrder()));
        return result;
    }
}