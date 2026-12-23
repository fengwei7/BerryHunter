package com.berry.backend.modules.game.simulation.component;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class WeaponHolderComponent {
    private List<WeaponState> slots = new ArrayList<>();
    private int activeSlot;
}
