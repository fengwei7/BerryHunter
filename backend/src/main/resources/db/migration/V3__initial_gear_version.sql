-- 初始装备发放标记：每个账号仅发放一次初始武器/物资（老账号首次加载时补发一次）
ALTER TABLE t_game_hideout ADD COLUMN IF NOT EXISTS initial_gear_version INTEGER NOT NULL DEFAULT 0;
