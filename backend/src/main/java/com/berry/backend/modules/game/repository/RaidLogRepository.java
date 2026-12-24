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

    /** 结算幂等按（用户 + 战局）判定：多人同战局每个玩家各自一条日志 */
    public RaidLog findByUserIdAndRaidCode(Long userId, String raidCode) {
        return mapper.selectOne(
                Wrappers.<RaidLog>lambdaQuery()
                        .eq(RaidLog::getUserId, userId)
                        .eq(RaidLog::getRaidCode, raidCode)
                        .last("LIMIT 1"));
    }
}
