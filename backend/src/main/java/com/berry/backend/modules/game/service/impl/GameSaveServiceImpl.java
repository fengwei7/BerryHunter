package com.berry.backend.modules.game.service.impl;

import com.berry.backend.modules.game.entity.PlayerCharacter;
import com.berry.backend.modules.game.entity.PlayerHideout;
import com.berry.backend.modules.game.exception.GameErrorCode;
import com.berry.backend.modules.game.exception.GameException;
import com.berry.backend.modules.game.repository.PlayerCharacterRepository;
import com.berry.backend.modules.game.repository.PlayerHideoutRepository;
import com.berry.backend.modules.game.service.GameSaveService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 游戏存档服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GameSaveServiceImpl implements GameSaveService {

    private final PlayerHideoutRepository hideoutRepository;
    private final PlayerCharacterRepository characterRepository;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlayerHideout loadOrCreateHideout(Long userId) {
        PlayerHideout hideout = hideoutRepository.findByUserId(userId);
        if (hideout == null) {
            hideout = new PlayerHideout();
            hideout.setUserId(userId);
            hideout.setRubles(0L);
            hideout.setHideoutLevel(1);
            hideout.setSafeBoxSize(1);
            hideout.setFacilityLevels("{}");
            hideout.setStashItems("[]");
            hideout.setLoadoutPresets("[]");
            hideoutRepository.save(hideout);
            log.info("Created new hideout for userId={}", userId);
        }
        return hideout;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlayerCharacter loadOrCreateCharacter(Long userId) {
        PlayerCharacter character = characterRepository.findByUserId(userId);
        if (character == null) {
            character = new PlayerCharacter();
            character.setUserId(userId);
            character.setHealthMax(100);
            character.setStaminaMax(100);
            character.setCarryWeightMax(30);
            character.setSkills("{}");
            character.setStats("{}");
            characterRepository.save(character);
            log.info("Created new character for userId={}", userId);
        }
        return character;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlayerHideout syncHideout(Long userId, String changes, Integer baseVersion) {
        PlayerHideout current = hideoutRepository.findByUserId(userId);
        if (current == null) {
            current = loadOrCreateHideout(userId);
        }

        // 乐观锁校验
        if (baseVersion != null && !baseVersion.equals(current.getVersion())) {
            log.warn("Hideout version conflict: userId={}, clientVersion={}, serverVersion={}",
                    userId, baseVersion, current.getVersion());
            throw new GameException(GameErrorCode.SAVE_VERSION_CONFLICT);
        }

        // TODO: MVP1 阶段简化处理，直接保存变更 JSON
        // 后续应解析 changes JSON，逐项校验并更新
        hideoutRepository.save(current);

        return hideoutRepository.findByUserId(userId);
    }
}
