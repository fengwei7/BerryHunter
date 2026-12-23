package com.berry.backend.modules.game.simulation.component;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class HealthComponent {
    private int current;
    private int max;
}
