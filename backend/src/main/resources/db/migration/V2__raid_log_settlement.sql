-- 战局日志补齐 BaseEntity 审计列与结算/回放字段（供 RaidLog 实体与服务端权威结算使用）
ALTER TABLE t_game_raid_log ADD COLUMN IF NOT EXISTS create_by VARCHAR(64);
ALTER TABLE t_game_raid_log ADD COLUMN IF NOT EXISTS update_by VARCHAR(64);
ALTER TABLE t_game_raid_log ADD COLUMN IF NOT EXISTS update_time TIMESTAMP(3);
ALTER TABLE t_game_raid_log ADD COLUMN IF NOT EXISTS deleted SMALLINT NOT NULL DEFAULT 0;
ALTER TABLE t_game_raid_log ADD COLUMN IF NOT EXISTS version INTEGER NOT NULL DEFAULT 1;
ALTER TABLE t_game_raid_log ADD COLUMN IF NOT EXISTS config_version VARCHAR(64);
ALTER TABLE t_game_raid_log ADD COLUMN IF NOT EXISTS layout_hash VARCHAR(64);
ALTER TABLE t_game_raid_log ADD COLUMN IF NOT EXISTS map_mode VARCHAR(16);
