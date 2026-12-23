-- 游戏配置表初始数据：启动时由 GameConfigServiceImpl 加载到内存缓存，房间开局绑定快照

-- 修改配置时更新对应 content 并递增 config_version，重启后端（或触发配置缓存刷新）后生效

INSERT INTO t_game_config_version
    (config_name, config_version, content_hash, content, create_by, create_time, update_by, update_time, deleted, version)
VALUES
    ('combat', '2026-12-23-1', NULL, $config$
{
  "defaultLoadout": [
    "ak74m",
    "pm"
  ],
  "armorPenetrationPerRating": 5.0,
  "armorBluntDamageFactor": 0.2,
  "armorDurabilityLossFactor": 0.25,
  "weapons": {
    "ak74m": {
      "name": "AK-74M",
      "damage": 36,
      "fireRateRpm": 650.0,
      "magazineSize": 30,
      "reserveAmmo": 90,
      "reloadTicks": 90,
      "spreadDegrees": 0.0,
      "spreadPerShotDegrees": 0.35,
      "maxSpreadDegrees": 4.0,
      "recoilPerShotDegrees": 0.4,
      "maxRecoilDegrees": 3.2,
      "recoilRecoveryTicks": 35,
      "ammoId": "ammo_545"
    },
    "pm": {
      "name": "PM 手枪",
      "damage": 18,
      "fireRateRpm": 300.0,
      "magazineSize": 8,
      "reserveAmmo": 24,
      "reloadTicks": 60,
      "spreadDegrees": 0.25,
      "spreadPerShotDegrees": 0.45,
      "maxSpreadDegrees": 3.0,
      "recoilPerShotDegrees": 0.3,
      "maxRecoilDegrees": 1.8,
      "recoilRecoveryTicks": 30,
      "ammoId": "ammo_918"
    }
  },
  "ammos": {
    "ammo_545": {
      "velocity": 900.0,
      "gravity": 40.0,
      "damageMultiplier": 1.0,
      "penetration": 25.0,
      "armorPenetration": 15.0,
      "maxRange": 1500.0,
      "falloffStart": 800.0,
      "falloffPerUnit": 0.001,
      "damageDecayPerPenetration": 0.15
    },
    "ammo_918": {
      "velocity": 600.0,
      "gravity": 35.0,
      "damageMultiplier": 1.0,
      "penetration": 12.0,
      "armorPenetration": 8.0,
      "maxRange": 900.0,
      "falloffStart": 500.0,
      "falloffPerUnit": 0.0015,
      "damageDecayPerPenetration": 0.18
    }
  },
  "limbMultipliers": {
    "HEAD": 2.0,
    "TORSO": 1.0,
    "STOMACH": 1.0,
    "ARM": 0.7,
    "LEG": 0.6
  },
  "explosion": {
    "radius": 140.0,
    "damage": 80,
    "fragmentCount": 8,
    "fragmentDamage": 15,
    "fragmentSpeed": 600.0,
    "fragmentPenetration": 10.0,
    "fuseTicks": 45,
    "throwSpeed": 420.0,
    "gravity": 600.0,
    "bounceDamping": 0.45,
    "knockback": 220.0,
    "occludedDamageFactor": 0.15,
    "fragmentSpreadDegrees": 360.0
  }
}
$config$::jsonb,
     'system', now(), 'system', now(), 0, 1)
ON CONFLICT (config_name) DO NOTHING;

INSERT INTO t_game_config_version
    (config_name, config_version, content_hash, content, create_by, create_time, update_by, update_time, deleted, version)
VALUES
    ('loot', '2026-12-23-1', NULL, $config$
{
  "items": {
    "ak74m": {
      "name": "AK-74M",
      "category": "WEAPON",
      "weight": 3.3,
      "gridWidth": 4,
      "gridHeight": 2,
      "tags": [
        "weapon",
        "rifle"
      ],
      "maxAffixes": 0,
      "lootTableId": "weapon"
    },
    "pm": {
      "name": "PM 手枪",
      "category": "WEAPON",
      "weight": 0.73,
      "gridWidth": 2,
      "gridHeight": 1,
      "tags": [
        "weapon",
        "pistol"
      ],
      "maxAffixes": 0,
      "lootTableId": "weapon"
    },
    "bandage": {
      "name": "绷带",
      "category": "MEDICAL",
      "weight": 0.1,
      "gridWidth": 1,
      "gridHeight": 1,
      "tags": [
        "medical"
      ],
      "maxAffixes": 0,
      "lootTableId": "common"
    },
    "ammo_545": {
      "name": "5.45 弹药",
      "category": "AMMO",
      "weight": 0.01,
      "gridWidth": 1,
      "gridHeight": 1,
      "tags": [
        "ammo"
      ],
      "maxAffixes": 0,
      "lootTableId": "ammo"
    },
    "gold_chain": {
      "name": "金链",
      "category": "VALUABLE",
      "weight": 0.5,
      "gridWidth": 1,
      "gridHeight": 1,
      "tags": [
        "valuable"
      ],
      "maxAffixes": 0,
      "lootTableId": "rare"
    },
    "hard_drive": {
      "name": "硬盘",
      "category": "VALUABLE",
      "weight": 0.3,
      "gridWidth": 1,
      "gridHeight": 1,
      "tags": [
        "valuable",
        "quest"
      ],
      "maxAffixes": 0,
      "lootTableId": "rare"
    },
    "dog_tag_scav": {
      "name": "Scav 狗牌",
      "category": "DOG_TAG",
      "weight": 0.05,
      "gridWidth": 1,
      "gridHeight": 1,
      "tags": [
        "dog_tag"
      ],
      "maxAffixes": 3,
      "lootTableId": "dog_tag"
    },
    "dog_tag_boss": {
      "name": "Boss 狗牌",
      "category": "DOG_TAG",
      "weight": 0.05,
      "gridWidth": 1,
      "gridHeight": 1,
      "tags": [
        "dog_tag"
      ],
      "maxAffixes": 3,
      "lootTableId": "dog_tag"
    }
  },
  "tables": {
    "common": [
      {
        "itemId": "bandage",
        "weight": 60,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "ammo_545",
        "weight": 40,
        "minCount": 1,
        "maxCount": 1
      }
    ],
    "ammo": [
      {
        "itemId": "ammo_545",
        "weight": 100,
        "minCount": 1,
        "maxCount": 1
      }
    ],
    "military": [
      {
        "itemId": "ammo_545",
        "weight": 50,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "gold_chain",
        "weight": 30,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "hard_drive",
        "weight": 20,
        "minCount": 1,
        "maxCount": 1
      }
    ],
    "rare": [
      {
        "itemId": "gold_chain",
        "weight": 50,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "hard_drive",
        "weight": 30,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "ammo_545",
        "weight": 20,
        "minCount": 1,
        "maxCount": 1
      }
    ]
  },
  "searchTicks": 45,
  "inventoryMaxSlots": 20,
  "inventoryMaxWeight": 30.0
}
$config$::jsonb,
     'system', now(), 'system', now(), 0, 1)
ON CONFLICT (config_name) DO NOTHING;

INSERT INTO t_game_config_version
    (config_name, config_version, content_hash, content, create_by, create_time, update_by, update_time, deleted, version)
VALUES
    ('affix', '2026-12-23-1', NULL, $config$
{
  "definitions": {
    "sharp": {
      "name": "锋锐",
      "flavorText": "子弹更懂骨头",
      "slot": "PREFIX",
      "allowedTags": [
        "all"
      ],
      "conflictGroups": [
        "damage"
      ],
      "weight": 100,
      "minItemLevel": 1,
      "tiers": [
        {
          "tier": 1,
          "minItemLevel": 1,
          "stats": [
            {
              "statKey": "DAMAGE_MULTIPLIER",
              "op": "ADD_PERCENT",
              "group": "damage",
              "min": 5,
              "max": 10
            }
          ]
        }
      ]
    },
    "nimble": {
      "name": "灵活",
      "flavorText": "腿比脑子快",
      "slot": "SUFFIX",
      "allowedTags": [
        "all"
      ],
      "conflictGroups": [
        "mobility"
      ],
      "weight": 80,
      "minItemLevel": 1,
      "tiers": [
        {
          "tier": 1,
          "minItemLevel": 1,
          "stats": [
            {
              "statKey": "MOVE_SPEED_MULTIPLIER",
              "op": "ADD_PERCENT",
              "group": "move",
              "min": 3,
              "max": 8
            }
          ]
        }
      ]
    },
    "thick_hide": {
      "name": "厚皮",
      "flavorText": "皮糙肉厚",
      "slot": "SUFFIX",
      "allowedTags": [
        "all"
      ],
      "conflictGroups": [
        "health"
      ],
      "weight": 80,
      "minItemLevel": 1,
      "tiers": [
        {
          "tier": 1,
          "minItemLevel": 1,
          "stats": [
            {
              "statKey": "MAX_HEALTH",
              "op": "ADD_FLAT",
              "group": "health",
              "min": 5,
              "max": 15
            }
          ]
        }
      ]
    },
    "slavic_economics": {
      "name": "斯拉夫经济学",
      "flavorText": "钱多的时候，连子弹都更贵一点",
      "slot": "MEME",
      "allowedTags": [
        "all"
      ],
      "conflictGroups": [
        "damage"
      ],
      "weight": 60,
      "minItemLevel": 1,
      "tiers": [
        {
          "tier": 1,
          "minItemLevel": 1,
          "stats": [
            {
              "statKey": "DAMAGE_MULTIPLIER",
              "op": "ADD_PERCENT",
              "group": "damage",
              "min": 8,
              "max": 15
            },
            {
              "statKey": "LOOT_SPEED",
              "op": "ADD_PERCENT",
              "group": "loot",
              "min": -12,
              "max": -5
            }
          ]
        }
      ]
    },
    "soviet_joke": {
      "name": "苏联笑话",
      "flavorText": "笑得太大声，连敌人都听见了",
      "slot": "MEME",
      "allowedTags": [
        "all"
      ],
      "conflictGroups": [
        "mobility"
      ],
      "weight": 60,
      "minItemLevel": 1,
      "tiers": [
        {
          "tier": 1,
          "minItemLevel": 1,
          "stats": [
            {
              "statKey": "LOOT_SPEED",
              "op": "ADD_PERCENT",
              "group": "loot",
              "min": 10,
              "max": 18
            },
            {
              "statKey": "MOVE_SPEED_MULTIPLIER",
              "op": "ADD_PERCENT",
              "group": "move",
              "min": -8,
              "max": -3
            }
          ]
        }
      ]
    },
    "planned_economy": {
      "name": "计划经济",
      "flavorText": "补给总会来，就是得排队",
      "slot": "MEME",
      "allowedTags": [
        "all"
      ],
      "conflictGroups": [
        "carry"
      ],
      "weight": 50,
      "minItemLevel": 1,
      "tiers": [
        {
          "tier": 1,
          "minItemLevel": 1,
          "stats": [
            {
              "statKey": "CARRY_WEIGHT",
              "op": "ADD_FLAT",
              "group": "carry",
              "min": 8,
              "max": 15
            },
            {
              "statKey": "DAMAGE_MULTIPLIER",
              "op": "ADD_PERCENT",
              "group": "damage",
              "min": -8,
              "max": -3
            }
          ]
        }
      ]
    },
    "queue_bread": {
      "name": "排队买面包",
      "flavorText": "面包没买到，但学会了翻箱倒柜",
      "slot": "MEME",
      "allowedTags": [
        "all"
      ],
      "conflictGroups": [
        "loot"
      ],
      "weight": 50,
      "minItemLevel": 1,
      "tiers": [
        {
          "tier": 1,
          "minItemLevel": 1,
          "stats": [
            {
              "statKey": "LOOT_SPEED",
              "op": "ADD_PERCENT",
              "group": "loot",
              "min": 12,
              "max": 20
            },
            {
              "statKey": "CARRY_WEIGHT",
              "op": "ADD_FLAT",
              "group": "carry",
              "min": -6,
              "max": -2
            }
          ]
        }
      ]
    }
  }
}
$config$::jsonb,
     'system', now(), 'system', now(), 0, 1)
ON CONFLICT (config_name) DO NOTHING;

INSERT INTO t_game_config_version
    (config_name, config_version, content_hash, content, create_by, create_time, update_by, update_time, deleted, version)
VALUES
    ('ai', '2026-12-23-1', NULL, $config$
{
  "ranks": {
    "SCAV": {
      "maxHealth": 50,
      "moveSpeed": 120.0,
      "visionRange": 420.0,
      "attackRange": 360.0,
      "preferredRange": 220.0,
      "weaponSlot": 1,
      "aimJitterDegrees": 5.0
    },
    "RAIDER": {
      "maxHealth": 80,
      "moveSpeed": 160.0,
      "visionRange": 520.0,
      "attackRange": 420.0,
      "preferredRange": 260.0,
      "weaponSlot": 0,
      "aimJitterDegrees": 3.0
    },
    "BOSS": {
      "maxHealth": 150,
      "moveSpeed": 140.0,
      "visionRange": 600.0,
      "attackRange": 480.0,
      "preferredRange": 280.0,
      "weaponSlot": 0,
      "aimJitterDegrees": 2.0
    }
  }
}
$config$::jsonb,
     'system', now(), 'system', now(), 0, 1)
ON CONFLICT (config_name) DO NOTHING;

INSERT INTO t_game_config_version
    (config_name, config_version, content_hash, content, create_by, create_time, update_by, update_time, deleted, version)
VALUES
    ('dog_tag', '2026-12-23-1', NULL, $config$
{
  "scavDrawChance": 1.0,
  "scavAffixCount": 1,
  "bossMinDraw": 2,
  "bossExtraDraw": 1,
  "bossAffixMin": 2,
  "bossAffixExtra": 1,
  "itemLevel": 1
}
$config$::jsonb,
     'system', now(), 'system', now(), 0, 1)
ON CONFLICT (config_name) DO NOTHING;
