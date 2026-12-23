package com.berry.backend.modules.game.simulation.dogtag;

import com.berry.backend.modules.game.simulation.affix.AffixConfig;
import com.berry.backend.modules.game.simulation.affix.AffixGenerator;
import com.berry.backend.modules.game.simulation.affix.AffixInstance;
import com.berry.backend.modules.game.simulation.component.AiComponent;
import com.berry.backend.modules.game.simulation.component.AiRank;
import com.berry.backend.modules.game.simulation.component.InventoryComponent;
import com.berry.backend.modules.game.simulation.component.PlayerComponent;
import com.berry.backend.modules.game.simulation.component.PlayerStatsComponent;
import com.berry.backend.modules.game.simulation.component.StatComponent;
import com.berry.backend.modules.game.simulation.engine.RoomContext;
import com.berry.backend.modules.game.simulation.engine.RoomState;
import com.berry.backend.modules.game.simulation.event.EntityKilledEvent;
import com.berry.backend.modules.game.simulation.item.InventoryManager;
import com.berry.backend.modules.game.simulation.item.ItemDefinition;
import com.berry.backend.modules.game.simulation.item.ItemInstance;
import com.berry.backend.modules.game.simulation.item.LootConfig;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.DogTagDrawnEvent;
import com.berry.backend.modules.game.simulation.protocol.RaidEventType;
import com.berry.backend.modules.game.simulation.random.RngStream;
import com.berry.backend.modules.game.simulation.stat.PlayerStatCalculator;
import com.berry.backend.modules.game.simulation.world.EntityType;
import com.berry.backend.modules.game.simulation.world.SimEntity;
import com.berry.backend.modules.game.simulation.world.System;

import java.util.ArrayList;
import java.util.List;

/**
 * 狗牌抽卡系统：击杀 Scav 普通抽/ Boss 大抽 -> 狗牌实例绑定词条 -> 局内即时叠加属性。
 * 带出后仅作纪念收藏，不提供永久属性成长。
 */
public final class DogTagSystem implements System {

    public static final int ORDER = 80;

    private final DogTagConfig config;
    private final LootConfig lootConfig;
    private final AffixConfig affixConfig;

    public DogTagSystem(DogTagConfig config, LootConfig lootConfig, AffixConfig affixConfig) {
        this.config = config;
        this.lootConfig = lootConfig;
        this.affixConfig = affixConfig;
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public void onAttach(RoomContext ctx) {
        ctx.events().subscribe(EntityKilledEvent.class, event -> handleKill(ctx, event));
    }

    @Override
    public void tick(RoomContext ctx, long tick, double dtSeconds) {
        // 抽卡在击杀事件中同步处理
    }

    private void handleKill(RoomContext ctx, EntityKilledEvent event) {
        if (ctx.state() != RoomState.RUNNING || event.killer() == null || event.victim() == null) {
            return;
        }
        SimEntity killer = ctx.world().getById(event.killer().getId());
        SimEntity victim = ctx.world().getById(event.victim().getId());
        if (killer == null || victim == null) {
            return;
        }
        InventoryComponent inventory = killer.get(InventoryComponent.class);
        if (inventory == null) {
            return;
        }
        AiComponent ai = victim.get(AiComponent.class);
        PlayerStatsComponent statsComponent = killer.get(PlayerStatsComponent.class);
        if (statsComponent != null && victim.getType() == EntityType.AI) {
            statsComponent.setKillsAi(statsComponent.getKillsAi() + 1);
        }
        AiRank rank = ai == null ? AiRank.SCAV : (ai.getRank() == null ? AiRank.SCAV : ai.getRank());
        boolean boss = rank == AiRank.BOSS;
        RngStream rng = ctx.rng().stream((boss ? "gacha.boss." : "gacha.scav.") + victim.getCode());
        if (!boss && rng.nextDouble() >= config.scavDrawChance()) {
            return;
        }
        int drawCount = boss ? config.bossMinDraw() + rng.nextInt(config.bossExtraDraw() + 1) : 1;
        String itemId = boss ? LootConfig.DOG_TAG_BOSS : LootConfig.DOG_TAG_SCAV;
        ItemDefinition def = lootConfig.item(itemId);
        String userCode = killer.get(PlayerComponent.class) == null ? null : killer.get(PlayerComponent.class).getUserCode();
        for (int i = 0; i < drawCount; i++) {
            String itemCode = ctx.nextItemInstanceCode();
            int affixCount = boss
                    ? config.bossAffixMin() + rng.nextInt(config.bossAffixExtra() + 1)
                    : config.scavAffixCount();
            RngStream affixRng = ctx.rng().stream("affix." + itemCode);
            List<AffixInstance> affixes = AffixGenerator.generate(
                    affixConfig, def.tags(), config.itemLevel(), affixRng, affixCount);
            ItemInstance item = new ItemInstance(itemCode, def.id(), def.name(), def.category(),
                    def.weight(), def.gridWidth(), def.gridHeight(), affixes);
            if (!InventoryManager.add(inventory, item)) {
                continue;
            }
            StatComponent stat = killer.get(StatComponent.class);
            if (stat != null) {
                PlayerStatCalculator.recompute(stat, inventory, affixConfig);
            }
            ctx.emitEvent(RaidEventType.DOG_TAG_DRAWN,
                    new DogTagDrawnEvent(userCode, item.itemInstanceCode(), item.itemId(), affixes));
        }
    }
}
