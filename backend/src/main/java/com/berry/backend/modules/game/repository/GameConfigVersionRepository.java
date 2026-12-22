package com.berry.backend.modules.game.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.berry.backend.common.repository.BaseRepository;
import com.berry.backend.modules.game.entity.GameConfigVersion;
import com.berry.backend.modules.game.mapper.GameConfigVersionMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 配置表版本仓储
 */
@Repository
public class GameConfigVersionRepository extends BaseRepository<GameConfigVersionMapper, GameConfigVersion> {

    public GameConfigVersionRepository(GameConfigVersionMapper mapper) {
        super(mapper);
    }

    public GameConfigVersion findByName(String name) {
        return mapper.selectOne(
                Wrappers.<GameConfigVersion>lambdaQuery()
                        .eq(GameConfigVersion::getConfigName, name)
                        .last("LIMIT 1")
        );
    }

    public List<GameConfigVersion> findAll() {
        return mapper.selectList(Wrappers.emptyWrapper());
    }
}
