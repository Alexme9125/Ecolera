package com.ecolera.ecera.rules;

import com.ecolera.ecera.common.config.ImaginaryGameplay;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Exposes the save's choice through vanilla item feature checks without changing registry IDs. */
public final class RuleItems {
    private RuleItems() {}

    /** Keeps normal machines on the vanilla block item path. */
    public static BlockItem block(String path, Block block, Item.Properties properties) {
        if (!ImaginaryGameplay.IDS.contains("ecera:" + path))
            return new BlockItem(block, properties);
        return new BlockItem(block, properties) {
            @Override
            public boolean isEnabled(FeatureFlagSet flags) {
                return !WorldRules.disabled() && super.isEnabled(flags);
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
            public boolean isEnabled(FeatureFlagSet flags) {
                return !WorldRules.disabled() && super.isEnabled(flags);
            }
        };
    }
}
