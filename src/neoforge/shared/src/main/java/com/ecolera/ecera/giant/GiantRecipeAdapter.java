package com.ecolera.ecera.giant;

import com.machinera.mhera.content.ProcessingMachine;
import com.machinera.mhera.industrial.WorkshopIngredient;
import com.machinera.mhera.industrial.WorkshopOutput;
import com.machinera.mhera.industrial.WorkshopRecipe;
import com.machinera.mhera.industrial.WorkshopRecipeRegistry;
import com.machinera.mhera.logistics.CellPlatform;
import com.machinera.mhera.logistics.CellProcessing;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * Extensible recipe adapter bridging a {@link GiantMachineType} to live Machinera 4.0.0 public
 * recipe registries ({@link ProcessingMachine}, {@link WorkshopRecipeRegistry}) or custom recipes.
 */
public interface GiantRecipeAdapter {

    /**
     * Resolved single-operation recipe match for one input lane.
     *
     * @param inputCount items consumed from the input slot per single operation
     * @param outputs output stacks produced per single operation (up to 3 for Ore Washer; for
     *     Recycler, holds 1x {@code mhera:scrap} template used for space checks and per-op rolls)
     * @param recycler when {@code true}, each completed operation independently rolls 1/8 scrap
     */
    record Result(int inputCount, List<ItemStack> outputs, boolean recycler) {}

    /** Returns {@code true} if {@code stack} is a valid input item for this giant machine. */
    boolean acceptsInput(ServerLevel level, ItemStack stack);

    /** Resolves the recipe for {@code input}, or {@code null} if none matches. */
    Result resolve(ServerLevel level, ItemStack input);

    /**
     * Standard Machinera {@link ProcessingMachine} adapter for Macerator, Compressor, and Extractor.
     *
     * @param machineId Machinera processing machine path ({@code "macerator"}, {@code "compressor"},
     *     {@code "extractor"})
     * @param rejectFilledCells when {@code true} (Compressor), rejects fluid-filled cells
     */
    static GiantRecipeAdapter processing(String machineId, boolean rejectFilledCells) {
        return new GiantRecipeAdapter() {
            @Override
            public boolean acceptsInput(ServerLevel level, ItemStack stack) {
                return resolve(level, stack) != null;
            }

            @Override
            public Result resolve(ServerLevel level, ItemStack input) {
                if (input == null || input.isEmpty()) {
                    return null;
                }
                if (rejectFilledCells && CellPlatform.containsFluid(input)) {
                    return null;
                }
                String id = GiantGasPlatform.itemId(input);
                if (id.isEmpty()) {
                    return null;
                }
                ProcessingMachine.Recipe recipe =
                        ProcessingMachine.recipe(
                                machineId,
                                id,
                                tag -> GiantGasPlatform.hasItemTag(input, tag));
                if (recipe == null || recipe.inputCount() <= 0) {
                    return null;
                }
                ItemStack out = GiantGasPlatform.itemStack(recipe.output(), recipe.outputCount());
                if (out.isEmpty()) {
                    return null;
                }
                out = CellProcessing.result(machineId, input, out);
                if (out.isEmpty()) return null;
                return new Result(recipe.inputCount(), List.of(out), false);
            }
        };
    }

    /**
     * Machinera Recycler adapter: delegates blacklist checks directly to
     * {@link WorkshopRecipeRegistry#isExcludedFromRecycling(ItemStack)}, consuming 1 item per
     * operation and rolling 1/8 {@code mhera:scrap} independently per operation.
     */
    static GiantRecipeAdapter recycler() {
        return new GiantRecipeAdapter() {
            @Override
            public boolean acceptsInput(ServerLevel level, ItemStack stack) {
                return stack != null
                        && !stack.isEmpty()
                        && !WorkshopRecipeRegistry.isExcludedFromRecycling(stack);
            }

            @Override
            public Result resolve(ServerLevel level, ItemStack input) {
                if (!acceptsInput(level, input)) {
                    return null;
                }
                ItemStack scrap = GiantGasPlatform.itemStack("mhera:scrap", 1);
                if (scrap.isEmpty()) {
                    return null;
                }
                return new Result(1, List.of(scrap), true);
            }
        };
    }

    /**
     * Machinera Ore Washing Plant adapter: queries live {@code ore_washer} recipes directly from
     * {@link WorkshopRecipeRegistry#recipesFor(String)} yielding up to 3 output stacks per
     * operation.
     */
    static GiantRecipeAdapter oreWasher() {
        return OreWasherAdapter.INSTANCE;
    }

    /**
     * Fluid-only Giant Fluid Recycler adapter: accepts no item-lane inputs because destruction
     * operates continuously on the internal fluid tank and emits {@code mhera:scrap}.
     */
    static GiantRecipeAdapter fluidRecycler() {
        return FluidRecyclerAdapter.INSTANCE;
    }

    /** Sentinel adapter for fluid-only giant recyclers that have no item-lane recipes. */
    final class FluidRecyclerAdapter implements GiantRecipeAdapter {

        static final FluidRecyclerAdapter INSTANCE = new FluidRecyclerAdapter();

        private FluidRecyclerAdapter() {}

        @Override
        public boolean acceptsInput(ServerLevel level, ItemStack stack) {
            return false;
        }

        @Override
        public Result resolve(ServerLevel level, ItemStack input) {
            return null;
        }
    }

    /** Live Machinera Ore Washer recipe resolver backed by {@link WorkshopRecipeRegistry}. */
    final class OreWasherAdapter implements GiantRecipeAdapter {

        static final OreWasherAdapter INSTANCE = new OreWasherAdapter();

        private OreWasherAdapter() {}

        @Override
        public boolean acceptsInput(ServerLevel level, ItemStack stack) {
            return resolve(level, stack) != null;
        }

        @Override
        public Result resolve(ServerLevel level, ItemStack input) {
            if (input == null || input.isEmpty()) {
                return null;
            }
            String itemId = GiantGasPlatform.itemId(input);
            if (itemId.isEmpty()) {
                return null;
            }
            for (WorkshopRecipe recipe :
                    WorkshopRecipeRegistry.recipesFor(WorkshopRecipeRegistry.ORE_WASHER)) {
                if (recipe.inputs().size() != 1 || recipe.outputs().isEmpty()) {
                    continue;
                }
                WorkshopIngredient req = recipe.inputs().get(0);
                if (!matches(req.id(), input, itemId)) {
                    continue;
                }
                var outputs = new ArrayList<ItemStack>(recipe.outputs().size());
                for (WorkshopOutput outEntry : recipe.outputs()) {
                    ItemStack stack =
                            GiantGasPlatform.itemStack(outEntry.id(), outEntry.count());
                    if (!stack.isEmpty()) {
                        outputs.add(stack);
                    }
                }
                // Reject incomplete results even when the missing item is only a byproduct.
                if (outputs.size() == recipe.outputs().size()) {
                    return new Result(req.count(), List.copyOf(outputs), false);
                }
            }
            return null;
        }

        private static boolean matches(String spec, ItemStack stack, String itemId) {
            if (spec == null || spec.isEmpty()) {
                return false;
            }
            if (spec.startsWith("#")) {
                return ProcessingMachine.matchesTagAlias(
                        spec.substring(1), tag -> GiantGasPlatform.hasItemTag(stack, tag));
            }
            return spec.equals(itemId);
        }
    }
}
