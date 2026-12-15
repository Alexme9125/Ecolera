package com.ecolera.ecera.storage;

import com.ecolera.ecera.common.storage.CountedInventory;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ToIntFunction;

/** Inventory discovery runs only on installation of a new variant. No blocks are placed. */
public final class ContainerCapacity {
    private static final Map<Block, ToIntFunction<ItemStack>> PROVIDERS = new ConcurrentHashMap<>();

    private ContainerCapacity() {}

    /** Register a slot-count provider for a custom block, including stack-dependent inventories. */
    public static void register(Block block, ToIntFunction<ItemStack> slots) {
        PROVIDERS.put(block, slots);
    }

    static int allowance(Level level, BlockPos pos, ItemStack sample) {
        if (!(sample.getItem() instanceof BlockItem item)) return 0;
        Block block = item.getBlock();
        if (block instanceof StorageBlock) return 0;
        try {
            return CountedInventory.capacityForSlots(slots(level, pos, block, sample));
        } catch (RuntimeException ignored) {
            // Some modded inventories require a placed block. They can supply a provider instead.
            return 0;
        }
    }

    private static int slots(Level level, BlockPos pos, Block block, ItemStack sample) {
        var provider = PROVIDERS.get(block);
        if (provider != null) return provider.applyAsInt(sample.copy());
        // These expose their inventory through a player, menu or a world-side wrapper.
        if (block == Blocks.ENDER_CHEST) return 27;
        if (block == Blocks.LECTERN || block == Blocks.JUKEBOX || block == Blocks.COMPOSTER)
            return 1;
        if (block == Blocks.CAMPFIRE || block == Blocks.SOUL_CAMPFIRE) return 4;
        var be =
                block instanceof EntityBlock entity
                        ? entity.newBlockEntity(pos, block.defaultBlockState())
                        : null;
        if (be instanceof Container container && container.getContainerSize() > 0)
            return container.getContainerSize();
        return StorageAdapter.handlerSlots(level, sample, be);
    }
}
