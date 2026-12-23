package com.berry.backend.modules.game.simulation.component;

import com.berry.backend.modules.game.simulation.item.ItemInstance;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ItemDropComponent {
    private ItemInstance item;
}
