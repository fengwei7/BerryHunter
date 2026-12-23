-- AK-74M 手感调整：散射只保留轻微随机影响，后坐力抬升更明显
UPDATE t_game_config_version
SET content = jsonb_set(
        jsonb_set(
            jsonb_set(
                jsonb_set(content,
                    '{weapons,ak74m,spreadPerShotDegrees}', '0.12'::jsonb, false),
                '{weapons,ak74m,maxSpreadDegrees}', '1.2'::jsonb, false),
            '{weapons,ak74m,recoilPerShotDegrees}', '0.5'::jsonb, false),
        '{weapons,ak74m,maxRecoilDegrees}', '4.0'::jsonb, false),
    config_version = '2026-12-23-2',
    update_by = 'system',
    update_time = now()
WHERE config_name = 'combat';
