package com.berry.backend.modules.game.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.berry.backend.modules.game.entity.GameConfigVersion;
import com.berry.backend.modules.game.exception.GameErrorCode;
import com.berry.backend.modules.game.exception.GameException;
import com.berry.backend.modules.game.mapper.GameConfigVersionMapper;
import com.berry.backend.modules.game.repository.GameConfigVersionRepository;
import com.berry.backend.modules.game.service.GameConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 游戏配置表服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GameConfigServiceImpl extends ServiceImpl<GameConfigVersionMapper, GameConfigVersion> implements GameConfigService {

    private final GameConfigVersionRepository configRepository;

    @Override
    public Map<String, String> getAllVersions() {
        List<GameConfigVersion> list = configRepository.findAll();
        Map<String, String> result = new LinkedHashMap<>();
        for (GameConfigVersion item : list) {
            result.put(item.getConfigName(), item.getConfigVersion());
        }
        return result;
    }

    @Override
    public GameConfigVersion getByName(String name) {
        GameConfigVersion config = configRepository.findByName(name);
        if (config == null) {
            throw new GameException(GameErrorCode.CONFIG_NOT_FOUND);
        }
        return config;
    }
}
