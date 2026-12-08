package com.ecolera.ecera.gas;

import com.ecolera.ecera.bridge.ForgeCompat;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;

/**
 * Seafloor Methane Ice Cluster block (light level 4, iron pickaxe+, drops self with no fortune
 * bonus, stable outside water).
 */
public final class MethaneIceClusterBlock extends Block {

    public MethaneIceClusterBlock() {
        super(
                ForgeCompat.iceBlockProperties()
                        .strength(2.5f, 4.0f)
                        .sound(SoundType.GLASS)
                        .requiresCorrectToolForDrops()
                        .noOcclusion()
                        .lightLevel(state -> 4));
    }
}
