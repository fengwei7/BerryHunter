package com.berry.backend.modules.game.vo;

import java.util.List;

public record WorkbenchCatalogVO(long rubles, List<WeaponModVO> mods,
                                 List<WeaponDurabilityVO> weapons,
                                 List<ArmorDurabilityVO> armors) {
}
