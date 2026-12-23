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
            state.setAmmoInMag(weapon.magazineSize());
            state.setReserveAmmo(weapon.reserveAmmo());
            holder.getSlots().add(state);
        }
        holder.setActiveSlot(0);
        return holder;
    }
}
