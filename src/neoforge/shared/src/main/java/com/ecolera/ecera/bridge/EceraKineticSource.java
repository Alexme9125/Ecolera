package com.ecolera.ecera.bridge;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/**
 * Implemented by Ecolera kinetic generator block entities that supply KU to Machinera's
 * {@code mhera:kinetic_generator}.
 *
 * <p>Hooked into {@code com.machinera.mhera.industrial.WorkshopKinetic#convert} via Mixin.
 */
public interface EceraKineticSource {

    /**
     * Draws kinetic units (KU) from this kinetic source through the specified face.
     *
     * @param level the server level
     * @param fromSide the face of this block entity from which the kinetic generator draws KU
     * @param maxRequestedKu maximum KU requested during this tick
     * @return actual KU delivered, clamped to {@code [0, maxRequestedKu]}
     */
    int eceraDrawKinetic(ServerLevel level, Direction fromSide, int maxRequestedKu);
}
