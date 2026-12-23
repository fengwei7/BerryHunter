package com.berry.backend.modules.game.simulation.component;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ArmorComponent {
    private int rating;
    private int durability;
    private boolean headProtection;
    private boolean torsoProtection;
}
