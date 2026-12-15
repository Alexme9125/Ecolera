package com.ecolera.ecera.compat;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.GasProcessMachine;
import com.ecolera.ecera.common.gas.GasProcessRegistry;
import com.ecolera.ecera.common.gas.OrganicFermenterEngine;
import com.ecolera.ecera.config.EceraConfig;
import com.ecolera.ecera.gas.GasRegistry;
import com.ecolera.ecera.gas.OrganicFermenterBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Default food fermentation shared by the two independent Forge recipe viewers. */
record FermenterFood(ItemStack input, int cultureMb, int biogasMb, int feCost) {
    private static final Logger LOG = LoggerFactory.getLogger(FermenterFood.class);

    static List<FermenterFood> entries() {
        var engine = new OrganicFermenterEngine();
        engine.configure(
                EceraConfig.organicFermenterBiogasPerHunger(),
                EceraConfig.organicFermenterCulturePerOp());
        var entries = new ArrayList<FermenterFood>();
        for (Item item : ForgeRegistries.ITEMS) {
            if (item == Items.AIR) continue;
            ItemStack stack;
            int nutrition;
            try {
                stack = item.getDefaultInstance();
                if (stack.isEmpty() || !stack.is(item)) continue;
                if (stack.getCount() != 1) stack = EceraBridgePlatform.copyWithCount(stack, 1);
                nutrition = OrganicFermenterBlockEntity.foodNutrition(stack);
            } catch (RuntimeException ex) {
                // A modded food hook may require a player even when queried by a machine.
                LOG.warn("Cannot inspect fermenter food {}", ForgeRegistries.ITEMS.getKey(item), ex);
                continue;
            }
            if (nutrition > 0 && usesDefaultRecipe(stack, nutrition)) {
                entries.add(
                        new FermenterFood(
                                stack,
                                engine.culturePerOpMb(),
                                engine.biogasYield(nutrition),
                                OrganicFermenterEngine.BASE_FE_PER_OP));
            }
        }
        return entries;
    }

    // An exact item or tag recipe for this fluid takes precedence in the machine too.
    private static boolean usesDefaultRecipe(ItemStack stack, int nutrition) {
        var match = GasProcessRegistry.DEFAULT.match(
                GasProcessMachine.ORGANIC_FERMENTER,
                EceraBridgePlatform.itemId(stack),
                stack.getCount(),
                nutrition,
                tag -> EceraBridgePlatform.hasItemTag(stack, tag),
                EceraIds.CULTURE_MEDIUM_ID,
                "forge",
                tag -> EceraBridgePlatform.hasFluidTag(GasRegistry.CULTURE_MEDIUM.get(), tag));
        return match.isPresent()
                && match.get().isFoodNutritionRecipe()
                && GasProcessRegistry.DEFAULT_ORGANIC_FERMENTER.id().equals(match.get().id());
    }
}
