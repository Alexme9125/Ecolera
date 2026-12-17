package com.ecolera.ecera.storage;

import com.ecolera.ecera.giant.EceraBlockEntityBase;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;

abstract class StorageSync extends EceraBlockEntityBase {
    private GoodsHandler.Journal goodsJournal;

    final GoodsHandler.Journal journal() {
        if (goodsJournal == null) goodsJournal = new GoodsHandler.Journal((StorageUnit) this);
        return goodsJournal;
    }

    StorageSync(BlockPos pos, BlockState state) {
        super(StorageRegistry.TYPE.get(), pos, state);
    }

    static int handlerSlots(
            net.minecraft.world.level.Level level, ItemStack sample, BlockEntity block) {
        var inventory = VanillaContainerWrapper.of(new SimpleContainer(sample.copy()));
        var handler =
                ItemAccess.forHandlerIndex(inventory, 0).getCapability(Capabilities.Item.ITEM);
        if (handler != null && handler.size() > 0) return handler.size();
        if (block == null) return 0;
        // Query the supplied, unplaced block entity. Never inspect the owner's actual inventory.
        var capability = Capabilities.Item.BLOCK;
        var view =
                level.getCapability(
                        capability, block.getBlockPos(), block.getBlockState(), block, null);
        if (view != null && view.size() > 0) return view.size();
        int slots = 0;
        for (var side : net.minecraft.core.Direction.values()) {
            var sided =
                    level.getCapability(
                            capability, block.getBlockPos(), block.getBlockState(), block, side);
            if (sided != null) slots = Math.max(slots, sided.size());
        }
        return slots;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return ((StorageUnit) this).visualTag();
    }

    @Override
    public void handleUpdateTag(ValueInput input) {
        var u = (StorageUnit) this;
        u.visibleFluid = input.getIntOr("Fluid", 0);
        u.visibleAmount = input.getIntOr("Volume", 0);
        u.visibleOccupied = input.getBooleanOr("Occupied", false);
    }

    @Override
    public void onDataPacket(Connection connection, ValueInput input) {
        handleUpdateTag(input);
    }
}
