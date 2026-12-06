package com.ecolera.ecera.giant;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.common.giant.GiantMachineKind;
import com.machinera.mhera.content.ProcessingMachine;
import com.machinera.mhera.industrial.WorkshopIngredient;
import com.machinera.mhera.industrial.WorkshopOutput;
import com.machinera.mhera.industrial.WorkshopRecipe;
import com.machinera.mhera.industrial.WorkshopRecipeRegistry;
import com.machinera.mhera.logistics.CellPlatform;
import com.machinera.mhera.logistics.CellProcessing;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Extensible Forge 1.19.2 strategy adapter bridging any {@link GiantMachineType} to live Machinera
 * 3.0.0 public recipe registries ({@link ProcessingMachine}, {@link WorkshopRecipeRegistry}) or
 * custom third-party processing rules.
 */
public interface GiantRecipeAdapter {

    record ResolvedRecipe(int inputCount, List<ItemStack> outputs, boolean recycler) {}

    /** Resolves a recipe for {@code input}, or returns {@code null} if none matches. */
    @Nullable ResolvedRecipe resolve(ItemStack input);

    /** Returns whether {@code input} is accepted by any recipe (ignoring stack count). */
    default boolean acceptsInput(ItemStack input) {
        if (input == null || input.isEmpty()) {
            return false;
        }
        ItemStack probe =
                input.getCount() >= 64 ? input : EceraBridgePlatform.copyWithCount(input, 64);
        return resolve(probe) != null;
    }

    /** Returns the single-operation recipe input count for {@code input}, or {@code 1} if none. */
    default int recipeInputCount(ItemStack input) {
        if (input == null || input.isEmpty()) {
            return 1;
        }
        ItemStack probe =
                EceraBridgePlatform.copyWithCount(input, Math.max(input.getCount(), 64));
        ResolvedRecipe resolved = resolve(probe);
        return resolved != null && resolved.inputCount() > 1 ? resolved.inputCount() : 1;
    }

    /** Backward-compatible static bridge delegating to {@link GiantMachineType#byKind}. */
    static @Nullable ResolvedRecipe match(GiantMachineKind kind, ItemStack input) {
        if (kind == null || input == null || input.isEmpty()) {
            return null;
        }
        return GiantMachineType.byKind(kind).recipeAdapter().resolve(input);
    }

    /** Backward-compatible static bridge delegating to {@link GiantMachineType#byKind}. */
    static boolean acceptsInput(GiantMachineKind kind, ItemStack input) {
        if (kind == null || input == null || input.isEmpty()) {
            return false;
        }
        return GiantMachineType.byKind(kind).recipeAdapter().acceptsInput(input);
    }

    /** Backward-compatible static bridge delegating to {@link GiantMachineType#byKind}. */
    static int recipeInputCount(GiantMachineKind kind, ItemStack input) {
        if (kind == null || input == null || input.isEmpty()) {
            return 1;
        }
        return GiantMachineType.byKind(kind).recipeAdapter().recipeInputCount(input);
    }

    /** Standard Machinera {@link ProcessingMachine} adapter for Macerator, Compressor, Extractor. */
    static GiantRecipeAdapter processing(String machineName, boolean rejectFilledCells) {
        return input -> BuiltInAdapters.matchProcessing(machineName, rejectFilledCells, input);
    }

    /** Machinera Recycler adapter delegating directly to {@link WorkshopRecipeRegistry}. */
    static GiantRecipeAdapter recycler() {
        return BuiltInAdapters::matchRecycler;
    }

    /** Machinera Ore Washing Plant multi-output adapter backed by {@link WorkshopRecipeRegistry}. */
    static GiantRecipeAdapter oreWasher() {
        return BuiltInAdapters::matchOreWasher;
    }

    final class BuiltInAdapters {

        private BuiltInAdapters() {}

        static @Nullable ResolvedRecipe matchProcessing(
                String machineName, boolean rejectFilledCells, ItemStack input) {
            if (input == null || input.isEmpty()) {
                return null;
            }
            if (rejectFilledCells && CellPlatform.containsFluid(input)) {
                return null;
            }
            String id = EceraBridgePlatform.itemId(input);
            if (id.isEmpty()) {
                return null;
            }
            Predicate<String> tagMatcher =
                    tagName -> {
                        String clean = tagName.startsWith("#") ? tagName.substring(1) : tagName;
                        ResourceLocation rl = ResourceLocation.tryParse(clean);
                        return rl != null && input.is(TagKey.create(Registry.ITEM_REGISTRY, rl));
                    };
            ProcessingMachine.Recipe recipe = ProcessingMachine.recipe(machineName, id, tagMatcher);
            if (recipe == null
                    || recipe.inputCount() <= 0
                    || input.getCount() < recipe.inputCount()) {
                return null;
            }
            Item outItem = EceraBridgePlatform.findItem(recipe.output());
            if (outItem == null) {
                return null;
            }
            ItemStack out =
                    CellProcessing.result(
                            machineName, input, new ItemStack(outItem, recipe.outputCount()));
            if (out.isEmpty()) {
                return null;
            }
            return new ResolvedRecipe(recipe.inputCount(), List.of(out), false);
        }

        static @Nullable ResolvedRecipe matchRecycler(ItemStack input) {
            if (input == null
                    || input.isEmpty()
                    || WorkshopRecipeRegistry.isExcludedFromRecycling(input)) {
                return null;
            }
            Item scrap = EceraBridgePlatform.findItem("mhera:scrap");
            if (scrap == null) {
                return null;
            }
            return new ResolvedRecipe(1, List.of(new ItemStack(scrap, 1)), true);
        }

        static @Nullable ResolvedRecipe matchOreWasher(ItemStack input) {
            if (input == null || input.isEmpty()) {
                return null;
            }
            String inputId = EceraBridgePlatform.itemId(input);
            if (inputId.isEmpty()) {
                return null;
            }
            for (WorkshopRecipe recipe :
                    WorkshopRecipeRegistry.recipesFor(WorkshopRecipeRegistry.ORE_WASHER)) {
                if (recipe.inputs().isEmpty() || recipe.outputs().isEmpty()) {
                    continue;
                }
                WorkshopIngredient req = recipe.inputs().get(0);
                if (input.getCount() < req.count()) {
                    continue;
                }
                if (!matchesStackSpec(input, inputId, req.id())) {
                    continue;
                }
                List<ItemStack> resolvedOuts = new ArrayList<>(recipe.outputs().size());
                for (WorkshopOutput outEntry : recipe.outputs()) {
                    Item outItem = EceraBridgePlatform.findItem(outEntry.id());
                    if (outItem != null && outEntry.count() > 0) {
                        resolvedOuts.add(new ItemStack(outItem, outEntry.count()));
                    }
                }
                if (!resolvedOuts.isEmpty()) {
                    return new ResolvedRecipe(req.count(), List.copyOf(resolvedOuts), false);
                }
            }
            return null;
        }

        private static boolean matchesStackSpec(ItemStack stack, String itemId, String spec) {
            if (spec == null || spec.isEmpty()) {
                return false;
            }
            if (spec.startsWith("#")) {
                return ProcessingMachine.matchesTagAlias(
                        spec.substring(1),
                        tag -> {
                            ResourceLocation rl = ResourceLocation.tryParse(tag);
                            return rl != null
                                    && stack.is(TagKey.create(Registry.ITEM_REGISTRY, rl));
                        });
            }
            return spec.equals(itemId);
        }
    }
}
