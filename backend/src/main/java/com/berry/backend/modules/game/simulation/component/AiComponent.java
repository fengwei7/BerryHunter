package com.berry.backend.modules.game.simulation.component;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AiComponent {
    private AiRank rank = AiRank.SCAV;
}
