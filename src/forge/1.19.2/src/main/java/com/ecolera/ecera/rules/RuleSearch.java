package com.ecolera.ecera.rules;

import net.minecraft.client.Minecraft;
import net.minecraft.client.searchtree.SearchRegistry;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RecipesUpdatedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Forge 1.19.2 builds two global creative search indexes before it knows which world will open. */
@Mod.EventBusSubscriber(modid = "ecera", value = Dist.CLIENT)
public final class RuleSearch {
    private static boolean filtered;

    private RuleSearch() {}

    /** Refresh once when switching between saves with different rules. */
    @SubscribeEvent
    public static void recipesUpdated(RecipesUpdatedEvent event) {
        if (filtered == WorldRules.disabled()) return;
        filtered = WorldRules.disabled();
        NonNullList<ItemStack> stacks = NonNullList.create();
        CreativeModeTab.TAB_SEARCH.fillItemList(stacks);
        var client = Minecraft.getInstance();
        client.populateSearchTree(SearchRegistry.CREATIVE_NAMES, stacks);
        client.populateSearchTree(SearchRegistry.CREATIVE_TAGS, stacks);
    }
}
