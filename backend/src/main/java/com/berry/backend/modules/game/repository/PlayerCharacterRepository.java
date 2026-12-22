package com.berry.backend.modules.game.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.berry.backend.common.repository.BaseRepository;
import com.berry.backend.modules.game.entity.PlayerCharacter;
import com.berry.backend.modules.game.mapper.PlayerCharacterMapper;
import org.springframework.stereotype.Repository;

/**
 * 角色属性与技能仓储
 */
@Repository
public class PlayerCharacterRepository extends BaseRepository<PlayerCharacterMapper, PlayerCharacter> {

    public PlayerCharacterRepository(PlayerCharacterMapper mapper) {
        super(mapper);
    }

    public PlayerCharacter findByUserId(Long userId) {
        return mapper.selectOne(
                Wrappers.<PlayerCharacter>lambdaQuery()
                        .eq(PlayerCharacter::getUserId, userId)
                        .eq(PlayerCharacter::getDeleted, 0)
                        .last("LIMIT 1")
        );
    }
}
