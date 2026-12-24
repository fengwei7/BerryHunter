package com.berry.backend.modules.game.vo;

import java.util.List;

public record WeaponModVO(String id, String name, String description, String slot,
                          List<String> allowedWeapons, int costRubles,
                          int damageDelta, int magazineSizeDelta, int reloadTicksDelta,
                          double spreadDegreesDelta, double spreadPerShotDegreesDelta,
                          double maxSpreadDegreesDelta, double recoilPerShotDegreesDelta,
                          double maxRecoilDegreesDelta) {
}
