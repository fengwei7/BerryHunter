package com.berry.backend.modules.game.simulation.component;

import lombok.Data;

@Data
public class InputComponent {
    private int keys;
    private double mouseAngle;
    private int mouseButtons;
    private long seq;
    private int clientTick;
    private int previousKeys;
    private boolean jumpRequested;
}
