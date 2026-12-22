package com.berry.backend.modules.game.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.berry.backend.common.repository.BaseRepository;
import com.berry.backend.modules.game.entity.PlayerHideout;
import com.berry.backend.modules.game.mapper.PlayerHideoutMapper;
import org.springframework.stereotype.Repository;

/**
 * 玩家藏身处存档仓储
 */
@Repository
public class PlayerHideoutRepository extends BaseRepository<PlayerHideoutMapper, PlayerHideout> {

    public PlayerHideoutRepository(PlayerHideoutMapper mapper) {
        super(mapper);
    }

    public PlayerHideout findByUserId(Long userId) {
        return mapper.selectOne(
                Wrappers.<PlayerHideout>lambdaQuery()
                        .eq(PlayerHideout::getUserId, userId)
                        .eq(PlayerHideout::getDeleted, 0)
                        .last("LIMIT 1")
        );
    }
}
