package com.berry.backend.modules.game.simulation.combat;

import java.util.ArrayList;
import java.util.List;

/**
 * 玩家带入战局的装备快照（由控制面从仓库构建，模拟层只消费）。
 * <p>
 * weapons 顺序即武器槽位顺序；armor/ammos 同样记录仓库物品实例编码，用于结算扣除/耐久与弹药回写。
 */
public record PlayerLoadout(List<DeployedWeapon> weapons, DeployedArmor armor,
                            List<DeployedAmmo> ammos) {

    public record DeployedWeapon(String weaponCode, String itemInstanceCode, List<String> mods,
                                 double durability) {
        public DeployedWeapon(String weaponCode, String itemInstanceCode) {
            this(weaponCode, itemInstanceCode, List.of(), -1.0);
        }

        public DeployedWeapon(String weaponCode, String itemInstanceCode, List<String> mods) {
            this(weaponCode, itemInstanceCode, mods, -1.0);
        }

        public DeployedWeapon {
            mods = mods == null ? List.of() : List.copyOf(mods);
        }
    }

    public record DeployedArmor(String armorId, String itemInstanceCode, double durability) {
    }

    public record DeployedAmmo(String itemId, String itemInstanceCode, int count) {
    }

    public PlayerLoadout(List<DeployedWeapon> weapons) {
        this(weapons, null, List.of());
    }

    public PlayerLoadout {
        weapons = weapons == null ? List.of() : List.copyOf(weapons);
        ammos = ammos == null ? List.of() : List.copyOf(ammos);
    }

    /** 测试/内部默认配装：不关联仓库物品实例（仅测试/兼容旧命令构造） */
    public static PlayerLoadout defaultTest() {
        return new PlayerLoadout(
                List.of(new DeployedWeapon(CombatConfig.AK74M, ""),
                        new DeployedWeapon(CombatConfig.PM, "")),
                null,
                List.of(new DeployedAmmo(CombatConfig.AMMO_545, "test-ammo-545", 90),
                        new DeployedAmmo(CombatConfig.AMMO_918, "test-ammo-918", 24)));
    }

    public List<String> deployedItemCodes() {
        List<String> codes = new ArrayList<>();
        weapons.stream().map(DeployedWeapon::itemInstanceCode)
                .filter(code -> code != null && !code.isBlank()).forEach(codes::add);
        if (armor != null && armor.itemInstanceCode() != null && !armor.itemInstanceCode().isBlank()) {
            codes.add(armor.itemInstanceCode());
        }
        ammos.stream().map(DeployedAmmo::itemInstanceCode)
                .filter(code -> code != null && !code.isBlank()).forEach(codes::add);
        return List.copyOf(codes);
    }
}
