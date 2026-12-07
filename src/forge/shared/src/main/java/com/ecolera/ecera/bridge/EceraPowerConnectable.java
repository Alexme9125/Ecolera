package com.ecolera.ecera.bridge;

import com.machinera.mhera.power.CableConnectable;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Implemented by Ecolera blocks that visually and physically connect to Machinera cables via
 * {@link CableConnectable}.
 */
public interface EceraPowerConnectable extends CableConnectable {

    /**
     * Reports whether an adjacent Machinera cable should connect to this block.
     *
     * @param state the block state of this block
     * @param side the face of this block touched by the cable, or {@code null} when side-agnostic
     * @return {@code true} if the cable should form a connection arm toward this block
     */
    default boolean eceraAcceptsCable(BlockState state, Direction side) {
        return true;
    }

    @Override
    default boolean connectsCable(BlockState state, Direction side) {
        return eceraAcceptsCable(state, side);
    }
}
