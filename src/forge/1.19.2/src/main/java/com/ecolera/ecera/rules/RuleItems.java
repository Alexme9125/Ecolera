package com.ecolera.ecera.rules;

import com.ecolera.ecera.common.config.ImaginaryGameplay;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Forge 1.19.2 builds creative search directly from each item, independently of the mod tab. */
public final class RuleItems {
    private RuleItems() {}

    /** Filters the mod tab and global search, and checks placement by automation. */
    public static BlockItem block(String path, Block block, Item.Properties properties) {
        if (!ImaginaryGameplay.IDS.contains("ecera:" + path))
            return new BlockItem(block, properties);
        return new BlockItem(block, properties) {
            @Override
            public void fillItemCategory(CreativeModeTab tab, NonNullList<ItemStack> stacks) {
                if (!WorldRules.disabled()) super.fillItemCategory(tab, stacks);
            }

            @Override
            protected boolean canPlace(BlockPlaceContext context, BlockState state) {
                return !WorldRules.disabled() && super.canPlace(context, state);
            }
        };
    }

    /** The core is the only standalone material gated by the world option. */
    public static Item core(Item.Properties properties) {
        return new Item(properties) {
            @Override
            public void fillItemCategory(CreativeModeTab tab, NonNullList<ItemStack> stacks) {
                if (!WorldRules.disabled()) super.fillItemCategory(tab, stacks);
            }
        };
    }
}
