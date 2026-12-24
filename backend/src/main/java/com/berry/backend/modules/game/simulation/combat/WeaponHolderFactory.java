package com.berry.backend.modules.game.simulation.combat;

import com.berry.backend.modules.game.simulation.component.WeaponHolderComponent;
import com.berry.backend.modules.game.simulation.component.WeaponState;

/**
 * 默认武器装备构造工具。
 */
public final class WeaponHolderFactory {

    private WeaponHolderFactory() {
    }

    public static WeaponHolderComponent createDefault(CombatConfig combatConfig) {
        WeaponHolderComponent holder = new WeaponHolderComponent();
        for (String weaponId : combatConfig.defaultLoadout()) {
            WeaponConfig weapon = combatConfig.weapon(weaponId);
            WeaponState state = new WeaponState();
            state.setWeaponId(weapon.id());
            state.setDurability(weapon.maxDurability());
            state.setLoadedAmmoId(weapon.ammoId());
            state.setSelectedAmmoId(weapon.ammoId());
            state.setAmmoInMag(weapon.magazineSize());
            state.setReserveAmmo(weapon.reserveAmmo());
            holder.getSlots().add(state);
        }
        holder.setActiveSlot(0);
        return holder;
    }

    public static WeaponHolderComponent createFromLoadout(CombatConfig combatConfig, PlayerLoadout loadout) {
        PlayerLoadout actual = loadout == null ? PlayerLoadout.defaultTest() : loadout;
        WeaponHolderComponent holder = new WeaponHolderComponent();
        for (PlayerLoadout.DeployedWeapon deployed : actual.weapons()) {
            WeaponConfig weapon = combatConfig.effectiveWeapon(deployed.weaponCode(), deployed.mods());
            WeaponState state = new WeaponState();
            state.setWeaponId(weapon.id());
            state.setItemInstanceCode(deployed.itemInstanceCode());
            state.setMods(deployed.mods());
            state.setDurability(deployed.durability() > 0.0 ? Math.min(deployed.durability(), weapon.maxDurability())
                    : weapon.maxDurability());
            state.setLoadedAmmoId(weapon.ammoId());
            state.setSelectedAmmoId(weapon.ammoId());
            state.setAmmoInMag(weapon.magazineSize());
            state.setReserveAmmo(weapon.reserveAmmo());
            holder.getSlots().add(state);
        }
        holder.setActiveSlot(0);
        return holder;
    }
}
