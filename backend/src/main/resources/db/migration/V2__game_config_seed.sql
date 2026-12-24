-- 游戏配置表初始数据（启动时由 GameConfigServiceImpl 加载到内存缓存，房间开局绑定快照）
-- 修改配置时更新对应 content 并递增 config_version，重启后端后生效


INSERT INTO t_game_config_version
    (config_name, config_version, content_hash, content, create_by, create_time, update_by, update_time, deleted, version)
VALUES
    ('combat', '2026-12-24-5', NULL, $config$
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
      "spreadPerShotDegrees": 0.12,
      "maxSpreadDegrees": 1.2,
      "recoilPerShotDegrees": 0.5,
      "maxRecoilDegrees": 4.0,
      "recoilRecoveryTicks": 35,
      "ammoId": "ammo_545",
      "maxDurability": 100,
      "durabilityLossPerShot": 0.25,
      "wornPenalty": 0.5,
      "repairCostPerPoint": 8.0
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
      "ammoId": "ammo_918",
      "maxDurability": 100,
      "durabilityLossPerShot": 0.2,
      "wornPenalty": 0.5,
      "repairCostPerPoint": 4.0
    },
    "m4a1": {
      "name": "M4A1",
      "damage": 32,
      "fireRateRpm": 750.0,
      "magazineSize": 30,
      "reserveAmmo": 120,
      "reloadTicks": 80,
      "spreadDegrees": 0.0,
      "spreadPerShotDegrees": 0.08,
      "maxSpreadDegrees": 0.9,
      "recoilPerShotDegrees": 0.35,
      "maxRecoilDegrees": 2.8,
      "recoilRecoveryTicks": 30,
      "ammoId": "ammo_556",
      "maxDurability": 100,
      "durabilityLossPerShot": 0.22,
      "wornPenalty": 0.5,
      "repairCostPerPoint": 10.0
    },
    "mp5": {
      "name": "MP5",
      "damage": 22,
      "fireRateRpm": 800.0,
      "magazineSize": 30,
      "reserveAmmo": 120,
      "reloadTicks": 75,
      "spreadDegrees": 0.3,
      "spreadPerShotDegrees": 0.18,
      "maxSpreadDegrees": 2.2,
      "recoilPerShotDegrees": 0.22,
      "maxRecoilDegrees": 1.6,
      "recoilRecoveryTicks": 25,
      "ammoId": "ammo_919",
      "maxDurability": 100,
      "durabilityLossPerShot": 0.18,
      "wornPenalty": 0.5,
      "repairCostPerPoint": 6.0
    }
  },
  "ammos": {
    "ammo_545": {
      "name": "5.45 PS",
      "caliber": "5.45x39",
      "velocity": 900,
      "gravity": 40,
      "damageMultiplier": 1.0,
      "penetration": 18,
      "armorDamageMultiplier": 1.0,
      "fragmentationChance": 0.35,
      "fragmentationDamageMultiplier": 1.5,
      "spreadModifier": 1.0,
      "recoilModifier": 1.0,
      "noiseMultiplier": 1.0,
      "maxRange": 1500,
      "falloffStart": 800,
      "falloffPerUnit": 0.001,
      "damageDecayPerPenetration": 0.15,
      "description": "标准弹：肉伤与穿透均衡"
    },
    "ammo_545_bp": {
      "name": "5.45 BP",
      "caliber": "5.45x39",
      "velocity": 880,
      "gravity": 40,
      "damageMultiplier": 0.93,
      "penetration": 32,
      "armorDamageMultiplier": 0.85,
      "fragmentationChance": 0.18,
      "fragmentationDamageMultiplier": 1.5,
      "spreadModifier": 1.03,
      "recoilModifier": 1.03,
      "noiseMultiplier": 1.0,
      "maxRange": 1500,
      "falloffStart": 850,
      "falloffPerUnit": 0.001,
      "damageDecayPerPenetration": 0.13,
      "description": "穿甲弹：高穿透，肉伤略低"
    },
    "ammo_545_us": {
      "name": "5.45 US 亚音速",
      "caliber": "5.45x39",
      "velocity": 320,
      "gravity": 35,
      "damageMultiplier": 0.85,
      "penetration": 8,
      "armorDamageMultiplier": 1.15,
      "fragmentationChance": 0.15,
      "fragmentationDamageMultiplier": 1.4,
      "spreadModifier": 0.9,
      "recoilModifier": 0.92,
      "noiseMultiplier": 0.55,
      "maxRange": 1000,
      "falloffStart": 400,
      "falloffPerUnit": 0.002,
      "damageDecayPerPenetration": 0.2,
      "description": "亚音速弹：低穿透、低噪音、更易控枪"
    },
    "ammo_556": {
      "name": "5.56 M855",
      "caliber": "5.56x45",
      "velocity": 920,
      "gravity": 40,
      "damageMultiplier": 1.0,
      "penetration": 22,
      "armorDamageMultiplier": 1.0,
      "fragmentationChance": 0.4,
      "fragmentationDamageMultiplier": 1.5,
      "spreadModifier": 1.0,
      "recoilModifier": 1.0,
      "noiseMultiplier": 1.0,
      "maxRange": 1600,
      "falloffStart": 900,
      "falloffPerUnit": 0.0009,
      "damageDecayPerPenetration": 0.14,
      "description": "标准步枪弹：破片概率较高"
    },
    "ammo_556_m995": {
      "name": "5.56 M995",
      "caliber": "5.56x45",
      "velocity": 980,
      "gravity": 40,
      "damageMultiplier": 0.95,
      "penetration": 38,
      "armorDamageMultiplier": 0.8,
      "fragmentationChance": 0.12,
      "fragmentationDamageMultiplier": 1.4,
      "spreadModifier": 1.04,
      "recoilModifier": 1.04,
      "noiseMultiplier": 1.0,
      "maxRange": 1600,
      "falloffStart": 950,
      "falloffPerUnit": 0.0008,
      "damageDecayPerPenetration": 0.12,
      "description": "重型穿甲弹：极高穿透"
    },
    "ammo_918": {
      "name": "9×18 PST",
      "caliber": "9x18",
      "velocity": 600,
      "gravity": 35,
      "damageMultiplier": 1.0,
      "penetration": 10,
      "armorDamageMultiplier": 1.0,
      "fragmentationChance": 0.25,
      "fragmentationDamageMultiplier": 1.4,
      "spreadModifier": 1.0,
      "recoilModifier": 1.0,
      "noiseMultiplier": 1.0,
      "maxRange": 900,
      "falloffStart": 500,
      "falloffPerUnit": 0.0015,
      "damageDecayPerPenetration": 0.18,
      "description": "标准手枪弹"
    },
    "ammo_918_pbm": {
      "name": "9×18 PBM 穿甲",
      "caliber": "9x18",
      "velocity": 520,
      "gravity": 35,
      "damageMultiplier": 0.9,
      "penetration": 18,
      "armorDamageMultiplier": 0.85,
      "fragmentationChance": 0.1,
      "fragmentationDamageMultiplier": 1.4,
      "spreadModifier": 1.08,
      "recoilModifier": 1.05,
      "noiseMultiplier": 1.0,
      "maxRange": 800,
      "falloffStart": 450,
      "falloffPerUnit": 0.0018,
      "damageDecayPerPenetration": 0.2,
      "description": "穿甲手枪弹：穿透更高、肉伤略低"
    },
    "ammo_919": {
      "name": "9×19 PST",
      "caliber": "9x19",
      "velocity": 450,
      "gravity": 30,
      "damageMultiplier": 1.0,
      "penetration": 12,
      "armorDamageMultiplier": 1.0,
      "fragmentationChance": 0.3,
      "fragmentationDamageMultiplier": 1.5,
      "spreadModifier": 1.0,
      "recoilModifier": 1.0,
      "noiseMultiplier": 1.0,
      "maxRange": 700,
      "falloffStart": 350,
      "falloffPerUnit": 0.002,
      "damageDecayPerPenetration": 0.2,
      "description": "标准冲锋枪弹"
    },
    "ammo_919_ap6": {
      "name": "9×19 AP6.3",
      "caliber": "9x19",
      "velocity": 500,
      "gravity": 30,
      "damageMultiplier": 0.9,
      "penetration": 26,
      "armorDamageMultiplier": 0.8,
      "fragmentationChance": 0.08,
      "fragmentationDamageMultiplier": 1.4,
      "spreadModifier": 1.05,
      "recoilModifier": 1.04,
      "noiseMultiplier": 1.0,
      "maxRange": 750,
      "falloffStart": 380,
      "falloffPerUnit": 0.0018,
      "damageDecayPerPenetration": 0.18,
      "description": "穿甲冲锋枪弹：高穿透"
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
  },
  "mods": {
    "ak_muzzle_brake": {
      "name": "AK 制退器",
      "description": "降低连发后坐力，略微收紧散射",
      "slot": "muzzle",
      "allowedWeapons": [
        "ak74m"
      ],
      "costRubles": 1500,
      "damageDelta": 0,
      "magazineSizeDelta": 0,
      "reloadTicksDelta": 0,
      "spreadDegreesDelta": 0.0,
      "spreadPerShotDegreesDelta": -0.02,
      "maxSpreadDegreesDelta": -0.1,
      "recoilPerShotDegreesDelta": -0.12,
      "maxRecoilDegreesDelta": -0.8
    },
    "ak_extended_mag": {
      "name": "AK 40 发弹匣",
      "description": "弹匣容量 +10，换弹略慢",
      "slot": "magazine",
      "allowedWeapons": [
        "ak74m"
      ],
      "costRubles": 1200,
      "damageDelta": 0,
      "magazineSizeDelta": 10,
      "reloadTicksDelta": 15,
      "spreadDegreesDelta": 0.0,
      "spreadPerShotDegreesDelta": 0.0,
      "maxSpreadDegreesDelta": 0.0,
      "recoilPerShotDegreesDelta": 0.0,
      "maxRecoilDegreesDelta": 0.0
    },
    "ak_foregrip": {
      "name": "AK 战术握把",
      "description": "改善连续射击散布",
      "slot": "grip",
      "allowedWeapons": [
        "ak74m"
      ],
      "costRubles": 1000,
      "damageDelta": 0,
      "magazineSizeDelta": 0,
      "reloadTicksDelta": 0,
      "spreadDegreesDelta": 0.0,
      "spreadPerShotDegreesDelta": -0.05,
      "maxSpreadDegreesDelta": -0.3,
      "recoilPerShotDegreesDelta": -0.05,
      "maxRecoilDegreesDelta": -0.2
    },
    "pm_match_trigger": {
      "name": "PM 比赛扳机",
      "description": "手枪首发与连发散布降低",
      "slot": "trigger",
      "allowedWeapons": [
        "pm"
      ],
      "costRubles": 600,
      "damageDelta": 2,
      "magazineSizeDelta": 0,
      "reloadTicksDelta": -5,
      "spreadDegreesDelta": -0.1,
      "spreadPerShotDegreesDelta": -0.1,
      "maxSpreadDegreesDelta": -0.2,
      "recoilPerShotDegreesDelta": -0.05,
      "maxRecoilDegreesDelta": -0.2
    },
    "pm_extended_mag": {
      "name": "PM 加长弹匣",
      "description": "弹匣容量 +4",
      "slot": "magazine",
      "allowedWeapons": [
        "pm"
      ],
      "costRubles": 500,
      "damageDelta": 0,
      "magazineSizeDelta": 4,
      "reloadTicksDelta": 10,
      "spreadDegreesDelta": 0.0,
      "spreadPerShotDegreesDelta": 0.0,
      "maxSpreadDegreesDelta": 0.0,
      "recoilPerShotDegreesDelta": 0.0,
      "maxRecoilDegreesDelta": 0.0
    },
    "m4_muzzle_brake": {
      "name": "M4 制退器",
      "description": "降低连发后坐力",
      "slot": "muzzle",
      "allowedWeapons": [
        "m4a1"
      ],
      "costRubles": 1600,
      "damageDelta": 0,
      "magazineSizeDelta": 0,
      "reloadTicksDelta": 0,
      "spreadDegreesDelta": 0.0,
      "spreadPerShotDegreesDelta": -0.01,
      "maxSpreadDegreesDelta": -0.1,
      "recoilPerShotDegreesDelta": -0.1,
      "maxRecoilDegreesDelta": -0.7
    },
    "m4_extended_mag": {
      "name": "M4 40 发弹匣",
      "description": "弹匣容量 +10",
      "slot": "magazine",
      "allowedWeapons": [
        "m4a1"
      ],
      "costRubles": 1300,
      "damageDelta": 0,
      "magazineSizeDelta": 10,
      "reloadTicksDelta": 12,
      "spreadDegreesDelta": 0.0,
      "spreadPerShotDegreesDelta": 0.0,
      "maxSpreadDegreesDelta": 0.0,
      "recoilPerShotDegreesDelta": 0.0,
      "maxRecoilDegreesDelta": 0.0
    },
    "mp5_foregrip": {
      "name": "MP5 垂直握把",
      "description": "改善连发散布与后坐力",
      "slot": "grip",
      "allowedWeapons": [
        "mp5"
      ],
      "costRubles": 900,
      "damageDelta": 0,
      "magazineSizeDelta": 0,
      "reloadTicksDelta": 0,
      "spreadDegreesDelta": 0.0,
      "spreadPerShotDegreesDelta": -0.05,
      "maxSpreadDegreesDelta": -0.3,
      "recoilPerShotDegreesDelta": -0.04,
      "maxRecoilDegreesDelta": -0.2
    },
    "mp5_extended_mag": {
      "name": "MP5 45 发弹匣",
      "description": "弹匣容量 +15",
      "slot": "magazine",
      "allowedWeapons": [
        "mp5"
      ],
      "costRubles": 800,
      "damageDelta": 0,
      "magazineSizeDelta": 15,
      "reloadTicksDelta": 10,
      "spreadDegreesDelta": 0.0,
      "spreadPerShotDegreesDelta": 0.0,
      "maxSpreadDegreesDelta": 0.0,
      "recoilPerShotDegreesDelta": 0.0,
      "maxRecoilDegreesDelta": 0.0
    }
  },
  "armors": {
    "armor_vest": {
      "name": "6B13 防弹衣",
      "armorClass": 3,
      "maxDurability": 80,
      "headProtection": false,
      "torsoProtection": true,
      "repairCostPerPoint": 6.0
    },
    "helmet_scav": {
      "name": "Scav 头盔",
      "armorClass": 2,
      "maxDurability": 40,
      "headProtection": true,
      "torsoProtection": false,
      "repairCostPerPoint": 4.0
    }
  }
}
$config$::jsonb,
     'system', now(), 'system', now(), 0, 1)
ON CONFLICT (config_name) DO NOTHING;

INSERT INTO t_game_config_version
    (config_name, config_version, content_hash, content, create_by, create_time, update_by, update_time, deleted, version)
VALUES
    ('loot', '2026-12-24-8', NULL, $config$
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
      "lootTableId": "common",
      "healAmount": 30
    },
    "ammo_545": {
      "name": "5.45 PS 弹药",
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
    },
    "m4a1": {
      "name": "M4A1",
      "category": "WEAPON",
      "weight": 3.1,
      "gridWidth": 4,
      "gridHeight": 2,
      "tags": [
        "weapon",
        "rifle"
      ],
      "maxAffixes": 0,
      "lootTableId": "weapon"
    },
    "mp5": {
      "name": "MP5",
      "category": "WEAPON",
      "weight": 2.5,
      "gridWidth": 3,
      "gridHeight": 2,
      "tags": [
        "weapon",
        "smg"
      ],
      "maxAffixes": 0,
      "lootTableId": "weapon"
    },
    "ammo_556": {
      "name": "5.56 M855 弹药",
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
    "ammo_919": {
      "name": "9×19 PST 弹药",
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
    "armor_vest": {
      "name": "6B13 防弹衣",
      "category": "ARMOR",
      "weight": 4.0,
      "gridWidth": 2,
      "gridHeight": 2,
      "tags": [
        "armor",
        "torso"
      ],
      "maxAffixes": 0,
      "lootTableId": "armor",
      "storageSlots": 4
    },
    "helmet_scav": {
      "name": "Scav 头盔",
      "category": "ARMOR",
      "weight": 1.2,
      "gridWidth": 2,
      "gridHeight": 1,
      "tags": [
        "armor",
        "helmet"
      ],
      "maxAffixes": 0,
      "lootTableId": "armor"
    },
    "ammo_918": {
      "name": "9×18 PST 弹药",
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
    "medkit": {
      "name": "急救包",
      "category": "MEDICAL",
      "weight": 0.4,
      "gridWidth": 1,
      "gridHeight": 1,
      "tags": [
        "medical"
      ],
      "maxAffixes": 0,
      "lootTableId": "rare",
      "healAmount": 60
    },
    "ammo_545_bp": {
      "name": "5.45 BP 弹药",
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
    "ammo_545_us": {
      "name": "5.45 US 亚音速 弹药",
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
    "ammo_556_m995": {
      "name": "5.56 M995 弹药",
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
    "ammo_918_pbm": {
      "name": "9×18 PBM 穿甲 弹药",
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
    "ammo_919_ap6": {
      "name": "9×19 AP6.3 弹药",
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
    "backpack_scav": {
      "name": "Scav 背包",
      "category": "BACKPACK",
      "weight": 1.5,
      "gridWidth": 2,
      "gridHeight": 2,
      "tags": [
        "backpack"
      ],
      "maxAffixes": 0,
      "lootTableId": "common",
      "storageSlots": 8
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
      },
      {
        "itemId": "ammo_918",
        "weight": 60,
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
      },
      {
        "itemId": "mp5",
        "weight": 8,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "ammo_919",
        "weight": 20,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "helmet_scav",
        "weight": 6,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "armor_vest",
        "weight": 4,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "medkit",
        "weight": 6,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "ammo_545_bp",
        "weight": 10,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "ammo_556_m995",
        "weight": 5,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "ammo_918_pbm",
        "weight": 8,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "ammo_919_ap6",
        "weight": 8,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "ammo_545_us",
        "weight": 6,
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
      },
      {
        "itemId": "m4a1",
        "weight": 8,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "ammo_556",
        "weight": 12,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "armor_vest",
        "weight": 8,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "medkit",
        "weight": 10,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "ammo_556_m995",
        "weight": 8,
        "minCount": 1,
        "maxCount": 1
      },
      {
        "itemId": "ammo_545_bp",
        "weight": 8,
        "minCount": 1,
        "maxCount": 1
      }
    ]
  },
  "searchTicks": 45,
  "inventoryMaxSlots": 20,
  "inventoryMaxWeight": 30.0,
  "ammoRoundsPerItem": 30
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

INSERT INTO t_game_config_version
    (config_name, config_version, content_hash, content, create_by, create_time, update_by, update_time, deleted, version)
VALUES
    ('map_generation', '2026-12-24-1', NULL, $config$
{
  "templates": {
    "factory": {
      "code": "factory",
      "minChunks": 8,
      "maxChunks": 14,
      "heightTiles": 24,
      "groundRow": 18,
      "hiddenBranchChance": 0.2,
      "endlessInitialChunks": 8,
      "pools": {
        "START": [
          {
            "code": "start_gate_a",
            "role": "START",
            "widthTiles": 14,
            "heightTiles": 24,
            "weight": 10,
            "entries": [
              "WEST",
              "EAST"
            ],
            "exits": [
              "WEST",
              "EAST"
            ],
            "platforms": [
              {
                "xTiles": 6,
                "yTiles": 14,
                "widthTiles": 4,
                "type": "SOLID"
              }
            ],
            "ladders": [
              {
                "xTiles": 4,
                "yTiles": 12,
                "heightTiles": 6
              }
            ],
            "lootAnchors": [
              {
                "id": "loot-start-a",
                "containerType": "drawer",
                "xTiles": 10,
                "yTiles": 17,
                "lootTableId": "common"
              }
            ],
            "aiSpawns": [],
            "spawnOffsetTiles": 2.0,
            "extractOffsetTiles": 0.0
          },
          {
            "code": "start_gate_b",
            "role": "START",
            "widthTiles": 14,
            "heightTiles": 24,
            "weight": 10,
            "entries": [
              "WEST",
              "EAST"
            ],
            "exits": [
              "WEST",
              "EAST"
            ],
            "platforms": [
              {
                "xTiles": 5,
                "yTiles": 14,
                "widthTiles": 4,
                "type": "SOLID"
              },
              {
                "xTiles": 10,
                "yTiles": 13,
                "widthTiles": 3,
                "type": "ONE_WAY"
              }
            ],
            "ladders": [],
            "lootAnchors": [
              {
                "id": "loot-start-b",
                "containerType": "crate",
                "xTiles": 11,
                "yTiles": 17,
                "lootTableId": "common"
              }
            ],
            "aiSpawns": [],
            "spawnOffsetTiles": 2.0,
            "extractOffsetTiles": 0.0
          }
        ],
        "COMBAT": [
          {
            "code": "factory_combat_a",
            "role": "COMBAT",
            "widthTiles": 16,
            "heightTiles": 24,
            "weight": 12,
            "entries": [
              "WEST",
              "EAST"
            ],
            "exits": [
              "WEST",
              "EAST"
            ],
            "platforms": [
              {
                "xTiles": 4,
                "yTiles": 14,
                "widthTiles": 4,
                "type": "SOLID"
              },
              {
                "xTiles": 9,
                "yTiles": 15,
                "widthTiles": 4,
                "type": "ONE_WAY"
              }
            ],
            "ladders": [
              {
                "xTiles": 12,
                "yTiles": 12,
                "heightTiles": 6
              }
            ],
            "lootAnchors": [
              {
                "id": "loot-combat-a",
                "containerType": "weapon_box",
                "xTiles": 12,
                "yTiles": 17,
                "lootTableId": "military"
              }
            ],
            "aiSpawns": [
              {
                "xTiles": 7,
                "yTiles": 17
              },
              {
                "xTiles": 13,
                "yTiles": 17
              }
            ],
            "spawnOffsetTiles": 0.0,
            "extractOffsetTiles": 0.0
          },
          {
            "code": "factory_combat_b",
            "role": "COMBAT",
            "widthTiles": 18,
            "heightTiles": 24,
            "weight": 10,
            "entries": [
              "WEST",
              "EAST"
            ],
            "exits": [
              "WEST",
              "EAST"
            ],
            "platforms": [
              {
                "xTiles": 3,
                "yTiles": 13,
                "widthTiles": 5,
                "type": "SOLID"
              },
              {
                "xTiles": 9,
                "yTiles": 11,
                "widthTiles": 5,
                "type": "SOLID"
              },
              {
                "xTiles": 14,
                "yTiles": 15,
                "widthTiles": 3,
                "type": "ONE_WAY"
              }
            ],
            "ladders": [
              {
                "xTiles": 8,
                "yTiles": 10,
                "heightTiles": 8
              }
            ],
            "lootAnchors": [
              {
                "id": "loot-combat-b",
                "containerType": "locker",
                "xTiles": 14,
                "yTiles": 17,
                "lootTableId": "common"
              }
            ],
            "aiSpawns": [
              {
                "xTiles": 6,
                "yTiles": 17
              },
              {
                "xTiles": 15,
                "yTiles": 17
              }
            ],
            "spawnOffsetTiles": 0.0,
            "extractOffsetTiles": 0.0
          },
          {
            "code": "factory_combat_c",
            "role": "COMBAT",
            "widthTiles": 16,
            "heightTiles": 24,
            "weight": 8,
            "entries": [
              "WEST",
              "EAST"
            ],
            "exits": [
              "WEST",
              "EAST"
            ],
            "platforms": [
              {
                "xTiles": 5,
                "yTiles": 14,
                "widthTiles": 5,
                "type": "SOLID"
              },
              {
                "xTiles": 11,
                "yTiles": 12,
                "widthTiles": 4,
                "type": "SOLID"
              }
            ],
            "ladders": [],
            "lootAnchors": [
              {
                "id": "loot-combat-c",
                "containerType": "ammo_box",
                "xTiles": 12,
                "yTiles": 17,
                "lootTableId": "ammo"
              }
            ],
            "aiSpawns": [
              {
                "xTiles": 8,
                "yTiles": 17
              }
            ],
            "spawnOffsetTiles": 0.0,
            "extractOffsetTiles": 0.0
          }
        ],
        "HIGH_VALUE": [
          {
            "code": "factory_vault_a",
            "role": "HIGH_VALUE",
            "widthTiles": 16,
            "heightTiles": 24,
            "weight": 10,
            "entries": [
              "WEST",
              "EAST"
            ],
            "exits": [
              "WEST",
              "EAST"
            ],
            "platforms": [
              {
                "xTiles": 5,
                "yTiles": 14,
                "widthTiles": 6,
                "type": "SOLID"
              },
              {
                "xTiles": 10,
                "yTiles": 11,
                "widthTiles": 4,
                "type": "SOLID"
              }
            ],
            "ladders": [
              {
                "xTiles": 4,
                "yTiles": 11,
                "heightTiles": 7
              }
            ],
            "lootAnchors": [
              {
                "id": "loot-vault-a1",
                "containerType": "safe",
                "xTiles": 11,
                "yTiles": 17,
                "lootTableId": "rare"
              },
              {
                "id": "loot-vault-a2",
                "containerType": "weapon_box",
                "xTiles": 12,
                "yTiles": 12,
                "lootTableId": "rare"
              }
            ],
            "aiSpawns": [
              {
                "xTiles": 8,
                "yTiles": 17
              },
              {
                "xTiles": 13,
                "yTiles": 17
              }
            ],
            "spawnOffsetTiles": 0.0,
            "extractOffsetTiles": 0.0
          }
        ],
        "CONNECTOR": [
          {
            "code": "factory_corridor_a",
            "role": "CONNECTOR",
            "widthTiles": 12,
            "heightTiles": 24,
            "weight": 10,
            "entries": [
              "WEST",
              "EAST"
            ],
            "exits": [
              "WEST",
              "EAST"
            ],
            "platforms": [
              {
                "xTiles": 4,
                "yTiles": 15,
                "widthTiles": 4,
                "type": "ONE_WAY"
              }
            ],
            "ladders": [],
            "lootAnchors": [
              {
                "id": "loot-conn-a",
                "containerType": "drawer",
                "xTiles": 7,
                "yTiles": 17,
                "lootTableId": "common"
              }
            ],
            "aiSpawns": [
              {
                "xTiles": 6,
                "yTiles": 17
              }
            ],
            "spawnOffsetTiles": 0.0,
            "extractOffsetTiles": 0.0
          },
          {
            "code": "factory_corridor_b",
            "role": "CONNECTOR",
            "widthTiles": 12,
            "heightTiles": 24,
            "weight": 10,
            "entries": [
              "WEST",
              "EAST"
            ],
            "exits": [
              "WEST",
              "EAST"
            ],
            "platforms": [
              {
                "xTiles": 6,
                "yTiles": 14,
                "widthTiles": 3,
                "type": "SOLID"
              }
            ],
            "ladders": [],
            "lootAnchors": [
              {
                "id": "loot-conn-b",
                "containerType": "crate",
                "xTiles": 8,
                "yTiles": 17,
                "lootTableId": "common"
              }
            ],
            "aiSpawns": [
              {
                "xTiles": 5,
                "yTiles": 17
              }
            ],
            "spawnOffsetTiles": 0.0,
            "extractOffsetTiles": 0.0
          }
        ],
        "HIDDEN": [
          {
            "code": "factory_secret_a",
            "role": "HIDDEN",
            "widthTiles": 12,
            "heightTiles": 24,
            "weight": 10,
            "entries": [
              "WEST",
              "EAST"
            ],
            "exits": [
              "WEST",
              "EAST"
            ],
            "platforms": [
              {
                "xTiles": 2,
                "yTiles": 15,
                "widthTiles": 3,
                "type": "SOLID"
              },
              {
                "xTiles": 7,
                "yTiles": 14,
                "widthTiles": 3,
                "type": "SOLID"
              }
            ],
            "ladders": [],
            "lootAnchors": [
              {
                "id": "loot-secret-a1",
                "containerType": "safe",
                "xTiles": 8,
                "yTiles": 17,
                "lootTableId": "rare"
              }
            ],
            "aiSpawns": [
              {
                "xTiles": 6,
                "yTiles": 17
              }
            ],
            "spawnOffsetTiles": 0.0,
            "extractOffsetTiles": 0.0
          }
        ],
        "END": [
          {
            "code": "factory_exit_a",
            "role": "END",
            "widthTiles": 14,
            "heightTiles": 24,
            "weight": 10,
            "entries": [
              "WEST",
              "EAST"
            ],
            "exits": [
              "WEST",
              "EAST"
            ],
            "platforms": [
              {
                "xTiles": 4,
                "yTiles": 14,
                "widthTiles": 4,
                "type": "SOLID"
              }
            ],
            "ladders": [],
            "lootAnchors": [
              {
                "id": "loot-exit-a",
                "containerType": "crate",
                "xTiles": 7,
                "yTiles": 17,
                "lootTableId": "common"
              }
            ],
            "aiSpawns": [
              {
                "xTiles": 6,
                "yTiles": 17
              }
            ],
            "spawnOffsetTiles": 0.0,
            "extractOffsetTiles": 11.0
          },
          {
            "code": "factory_exit_b",
            "role": "END",
            "widthTiles": 14,
            "heightTiles": 24,
            "weight": 10,
            "entries": [
              "WEST",
              "EAST"
            ],
            "exits": [
              "WEST",
              "EAST"
            ],
            "platforms": [
              {
                "xTiles": 3,
                "yTiles": 14,
                "widthTiles": 4,
                "type": "SOLID"
              }
            ],
            "ladders": [
              {
                "xTiles": 9,
                "yTiles": 12,
                "heightTiles": 6
              }
            ],
            "lootAnchors": [
              {
                "id": "loot-exit-b",
                "containerType": "drawer",
                "xTiles": 5,
                "yTiles": 17,
                "lootTableId": "common"
              }
            ],
            "aiSpawns": [
              {
                "xTiles": 8,
                "yTiles": 17
              }
            ],
            "spawnOffsetTiles": 0.0,
            "extractOffsetTiles": 11.0
          }
        ]
      },
      "midRoleWeights": {
        "COMBAT": 0.55,
        "HIGH_VALUE": 0.15,
        "CONNECTOR": 0.3
      }
    }
  }
}
$config$::jsonb,
     'system', now(), 'system', now(), 0, 1)
ON CONFLICT (config_name) DO NOTHING;

INSERT INTO t_game_config_version
    (config_name, config_version, content_hash, content, create_by, create_time, update_by, update_time, deleted, version)
VALUES
    ('trader', '2026-12-24-6', NULL, $config$
{
  "goods": {
    "ak74m": {
      "buyPrice": 32000,
      "sellPrice": 16000
    },
    "pm": {
      "buyPrice": 6500,
      "sellPrice": 3000
    },
    "ammo_545": {
      "buyPrice": 900,
      "sellPrice": 300
    },
    "ammo_918": {
      "buyPrice": 480,
      "sellPrice": 150
    },
    "bandage": {
      "buyPrice": 300,
      "sellPrice": 80
    },
    "gold_chain": {
      "buyPrice": 0,
      "sellPrice": 1200
    },
    "hard_drive": {
      "buyPrice": 0,
      "sellPrice": 800
    },
    "dog_tag_scav": {
      "buyPrice": 0,
      "sellPrice": 500
    },
    "dog_tag_boss": {
      "buyPrice": 0,
      "sellPrice": 1500
    },
    "m4a1": {
      "buyPrice": 28000,
      "sellPrice": 14000
    },
    "mp5": {
      "buyPrice": 12000,
      "sellPrice": 6000
    },
    "ammo_556": {
      "buyPrice": 1000,
      "sellPrice": 350
    },
    "ammo_919": {
      "buyPrice": 400,
      "sellPrice": 130
    },
    "armor_vest": {
      "buyPrice": 8000,
      "sellPrice": 4000
    },
    "helmet_scav": {
      "buyPrice": 3500,
      "sellPrice": 1700
    },
    "medkit": {
      "buyPrice": 800,
      "sellPrice": 250
    },
    "ammo_545_bp": {
      "buyPrice": 1800,
      "sellPrice": 600
    },
    "ammo_545_us": {
      "buyPrice": 1200,
      "sellPrice": 400
    },
    "ammo_556_m995": {
      "buyPrice": 2400,
      "sellPrice": 800
    },
    "ammo_918_pbm": {
      "buyPrice": 900,
      "sellPrice": 300
    },
    "ammo_919_ap6": {
      "buyPrice": 1400,
      "sellPrice": 450
    },
    "backpack_scav": {
      "buyPrice": 2500,
      "sellPrice": 1200
    }
  }
}
$config$::jsonb,
     'system', now(), 'system', now(), 0, 1)
ON CONFLICT (config_name) DO NOTHING;
