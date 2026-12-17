package com.ecolera.ecera.kinetic;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Registration entry point for the shared wind and water instrument panel. */
public final class AdvancedKineticScreen extends RotorScreen {
    /** Opens the native container using the current rotor and generator readings. */
    public AdvancedKineticScreen(AdvancedKineticMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }
}
