package com.berry.backend.modules.game.simulation.combat;

import java.util.ArrayList;
import java.util.List;

/**
 * 玩家带入战局的装备快照（由控制面从仓库构建，模拟层只消费）。
 * <p>
 * weapons 顺序即武器槽位顺序；itemInstanceCode 对应仓库物品实例，用于结算时扣除/保留。
 */
public record PlayerLoadout(List<DeployedWeapon> weapons) {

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

    public PlayerLoadout {
        weapons = weapons == null ? List.of() : List.copyOf(weapons);
    }

    /** 测试/内部默认配装：不关联仓库物品实例（仅测试/兼容旧命令构造） */
    public static PlayerLoadout defaultTest() {
        return new PlayerLoadout(List.of(
                new DeployedWeapon(CombatConfig.AK74M, ""),
                new DeployedWeapon(CombatConfig.PM, "")));
    }

    public List<String> deployedItemCodes() {
        return weapons.stream()
                .map(DeployedWeapon::itemInstanceCode)
                .filter(code -> code != null && !code.isBlank())
                .toList();
    }
}
