package com.berry.backend.modules.game.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.berry.backend.modules.game.entity.GameConfigVersion;
import com.berry.backend.modules.game.exception.GameErrorCode;
import com.berry.backend.modules.game.exception.GameException;
import com.berry.backend.modules.game.mapper.GameConfigVersionMapper;
import com.berry.backend.modules.game.repository.GameConfigVersionRepository;
import com.berry.backend.modules.game.service.GameConfigService;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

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

    @Override
    public ConfigSnapshot loadSnapshot() {
        List<GameConfigVersion> list = configRepository.findAll();
        if (list == null || list.isEmpty()) {
            return ConfigSnapshot.empty();
        }
        Map<String, GameConfigVersion> sorted = new TreeMap<>();
        for (GameConfigVersion item : list) {
            if (item != null && item.getConfigName() != null) {
                sorted.put(item.getConfigName(), item);
            }
        }
        if (sorted.isEmpty()) {
            return ConfigSnapshot.empty();
        }
        Map<String, String> versions = new LinkedHashMap<>();
        Map<String, String> contents = new LinkedHashMap<>();
        StringBuilder hashInput = new StringBuilder();
        for (Map.Entry<String, GameConfigVersion> entry : sorted.entrySet()) {
            GameConfigVersion item = entry.getValue();
            versions.put(entry.getKey(), item.getConfigVersion());
            contents.put(entry.getKey(), item.getContent());
            hashInput.append(entry.getKey()).append('=')
                    .append(item.getConfigVersion()).append('\n');
        }
        return new ConfigSnapshot(sha256Hex(hashInput.toString()), versions, contents);
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
