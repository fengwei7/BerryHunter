package com.berry.backend.modules.system.service;

import com.berry.backend.modules.chat.websocket.WebSocketSessionManager;
import com.berry.backend.modules.system.entity.SysUser;
import com.berry.backend.modules.system.repository.SysUserRepository;
import com.berry.backend.modules.system.vo.OnlineUserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 在线用户查询服务（只读，不侵入 WebSocketSessionManager）
 */
@Service
@RequiredArgsConstructor
public class OnlineUserQueryService {

    private final WebSocketSessionManager sessionManager;
    private final SysUserRepository userRepository;

    public int count() {
        return sessionManager.getOnlineUserIds().size();
    }

    public List<OnlineUserVO> list(String usernameKeyword) {
        Set<Long> userIds = sessionManager.getOnlineUserIds();
        if (userIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<SysUser> users = userRepository.findByIds(new ArrayList<>(userIds));
        return users.stream()
                .filter(u -> u.getDeleted() == null || u.getDeleted() == 0)
                .filter(u -> usernameKeyword == null || usernameKeyword.isEmpty()
                        || u.getUsername().contains(usernameKeyword)
                        || (u.getNickname() != null && u.getNickname().contains(usernameKeyword)))
                .map(u -> {
                    OnlineUserVO vo = new OnlineUserVO();
                    vo.setUserId(u.getId());
                    vo.setUsername(u.getUsername());
                    vo.setNickname(u.getNickname());
                    vo.setSessionCount(sessionManager.getSessionCount(u.getId()));
                    return vo;
                })
                .collect(Collectors.toList());
    }
}
