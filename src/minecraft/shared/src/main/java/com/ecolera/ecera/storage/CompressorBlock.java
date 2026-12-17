package com.ecolera.ecera.storage;

import com.ecolera.ecera.common.giant.BlockFace;
import com.ecolera.ecera.common.giant.GiantCornerPort;
import com.ecolera.ecera.common.giant.GiantPortPermissions;
import com.ecolera.ecera.common.storage.ItemPortSettings;
import com.ecolera.ecera.common.storage.StorageKind;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Two independent outward faces share a corner block. Tanks keep their original state schema. */
final class CompressorBlock extends StorageBlock {
    static final IntegerProperty X_MODE = IntegerProperty.create("port_x", 0, 3);
    static final IntegerProperty Z_MODE = IntegerProperty.create("port_z", 0, 3);

    CompressorBlock(Properties properties, StorageKind kind) {
        super(properties, kind);
        registerDefaultState(defaultBlockState().setValue(X_MODE, 0).setValue(Z_MODE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(X_MODE, Z_MODE);
    }

    static IntegerProperty property(GiantCornerPort port) {
        return ItemPortSettings.face(port).stepX() == 0 ? Z_MODE : X_MODE;
    }

    static BlockState visual(BlockState state, GiantPortPermissions modes) {
        int part = state.getValue(PART);
        if (part < 1 || part > 9) return state;
        var x = ItemPortSettings.at(part, part % 3 == 1 ? BlockFace.WEST : BlockFace.EAST);
        if (x == null) return state;
        var z = ItemPortSettings.at(part, part <= 3 ? BlockFace.NORTH : BlockFace.SOUTH);
        return state.setValue(X_MODE, modes.get(x).code()).setValue(Z_MODE, modes.get(z).code());
    }
}
