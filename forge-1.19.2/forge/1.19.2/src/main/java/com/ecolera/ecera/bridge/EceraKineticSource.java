package com.ecolera.ecera.bridge;

import com.machinera.mhera.power.WorldKineticSource;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/**
 * Implemented by Ecolera kinetic generator block entities that supply KU to Machinera's
 * {@code mhera:kinetic_generator} via {@link WorldKineticSource}.
 */
public interface EceraKineticSource extends WorldKineticSource {

    /**
     * Draws kinetic units (KU) from this kinetic source through the specified face.
     *
     * @param level the server level
     * @param fromSide the face of this block entity from which the kinetic generator draws KU
     * @param maxRequestedKu maximum KU requested during this tick
     * @return actual KU delivered, clamped to {@code [0, maxRequestedKu]}
     */
    int eceraDrawKinetic(ServerLevel level, Direction fromSide, int maxRequestedKu);

    @Override
    default int drawKinetic(ServerLevel level, Direction side, int maxKu) {
        return eceraDrawKinetic(level, side, maxKu);
    }
}
