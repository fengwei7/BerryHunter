package com.berry.backend.modules.game.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.berry.backend.common.repository.BaseRepository;
import com.berry.backend.modules.game.entity.RaidLog;
import com.berry.backend.modules.game.mapper.RaidLogMapper;
import org.springframework.stereotype.Repository;

/**
 * 战局日志仓储。
 */
@Repository
public class RaidLogRepository extends BaseRepository<RaidLogMapper, RaidLog> {

    public RaidLogRepository(RaidLogMapper mapper) {
        super(mapper);
    }

    public RaidLog findByRaidCode(String raidCode) {
        return mapper.selectOne(
                Wrappers.<RaidLog>lambdaQuery()
                        .eq(RaidLog::getRaidCode, raidCode)
                        .last("LIMIT 1"));
    }
}
