package com.ecolera.ecera.storage;

import com.ecolera.ecera.giant.EceraBlockEntityBase;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;

abstract class StorageSync extends EceraBlockEntityBase {
    StorageSync(BlockPos pos, BlockState state) {
        super(StorageRegistry.TYPE.get(), pos, state);
    }

    static int handlerSlots(
            net.minecraft.world.level.Level level, ItemStack sample, BlockEntity block) {
        var handler = sample.getCapability(Capabilities.ItemHandler.ITEM);
        if (handler != null && handler.getSlots() > 0) return handler.getSlots();
        if (block == null) return 0;
        // Query the supplied, unplaced block entity. Never inspect the owner's actual inventory.
        var capability = Capabilities.ItemHandler.BLOCK;
        var view =
                level.getCapability(
                        capability, block.getBlockPos(), block.getBlockState(), block, null);
        if (view != null && view.getSlots() > 0) return view.getSlots();
        int slots = 0;
        for (var side : net.minecraft.core.Direction.values()) {
            var sided =
                    level.getCapability(
                            capability, block.getBlockPos(), block.getBlockState(), block, side);
            if (sided != null) slots = Math.max(slots, sided.getSlots());
        }
        return slots;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return ((StorageUnit) this).visualTag();
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        var u = (StorageUnit) this;
        u.visibleFluid = tag.getInt("Fluid");
        u.visibleAmount = tag.getInt("Volume");
        u.visibleOccupied = tag.getBoolean("Occupied");
    }

    @Override
    public void onDataPacket(
            Connection connection,
            ClientboundBlockEntityDataPacket packet,
            HolderLookup.Provider registries) {
        if (packet.getTag() != null) handleUpdateTag(packet.getTag(), registries);
    }
}
