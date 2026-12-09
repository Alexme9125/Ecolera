package com.ecolera.ecera.common.gas;

import com.ecolera.ecera.common.config.EceraIds;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Open, immutable processing recipe for the Water Gas Machine, Culture Incubator, or Organic
 * Fermenter, registerable via {@link GasProcessRegistry} or datapack JSON
 * ({@code data/<ns>/ecera_gas_recipes/*.json}).
 *
 * @param id                    unique namespaced recipe ID
 * @param machine               target machine ({@link GasProcessMachine})
 * @param inputItemOrTag        input item ID ({@code "ns:item"}), tag ({@code "#ns:tag"}), or empty
 *                              for dynamic nutrition-based Organic Fermenter recipes
 * @param inputCount            required item count per operation ({@code >= 1})
 * @param inputFluidOrTag       required input fluid ID ({@code "minecraft:water"}) or tag ({@code "#c:water"})
 * @param inputFluidMb          input fluid consumed per operation in mB ({@code >= 0})
 * @param outputFluidId         produced fluid registry ID (e.g. {@code "ecera:water_gas"})
 * @param outputFluidMb         fixed output fluid produced per operation in mB ({@code 0} when
 *                              {@code nutritionMultiplierMb > 0})
 * @param euCost                total EU required for one operation ({@code >= 0})
 * @param ticks                 base operation duration in ticks ({@code >= 1})
 * @param nutritionMultiplierMb optional multiplier for Organic Fermenter food nutrition
 *                              ({@code yield = nutrition * nutritionMultiplierMb})
 * @param requiredMod           optional primary mod ID required for this recipe to load (empty = always active)
 * @param requiredMods          immutable list of all mod IDs required for this recipe to load
 */
public record GasProcessRecipe(
        String id,
        GasProcessMachine machine,
        String inputItemOrTag,
        int inputCount,
        String inputFluidOrTag,
        int inputFluidMb,
        String outputFluidId,
        int outputFluidMb,
        int euCost,
        int ticks,
        int nutritionMultiplierMb,
        String requiredMod,
        List<String> requiredMods
) {

    public GasProcessRecipe {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(machine, "machine");
        if (id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        inputItemOrTag = inputItemOrTag == null ? "" : inputItemOrTag.trim();
        if (inputCount < 1) {
            throw new IllegalArgumentException("inputCount must be >= 1");
        }
        inputFluidOrTag = inputFluidOrTag == null ? "" : inputFluidOrTag.trim();
        if (inputFluidMb < 0) {
            throw new IllegalArgumentException("inputFluidMb must be >= 0");
        }
        Objects.requireNonNull(outputFluidId, "outputFluidId");
        if (outputFluidId.isBlank()) {
            throw new IllegalArgumentException("outputFluidId must not be blank");
        }
        outputFluidId = outputFluidId.trim();
        if (outputFluidMb < 0) {
            throw new IllegalArgumentException("outputFluidMb must be >= 0");
        }
        if (euCost < 0) {
            throw new IllegalArgumentException("euCost must be >= 0");
        }
        if (ticks < 1) {
            throw new IllegalArgumentException("ticks must be >= 1");
        }
        if (nutritionMultiplierMb < 0) {
            throw new IllegalArgumentException("nutritionMultiplierMb must be >= 0");
        }
        if (outputFluidMb == 0 && nutritionMultiplierMb == 0) {
            throw new IllegalArgumentException("Either outputFluidMb or nutritionMultiplierMb must be > 0");
        }
        requiredMods = normalizeRequiredMods(requiredMod, requiredMods);
        requiredMod = requiredMods.isEmpty() ? "" : requiredMods.get(0);
    }

    /** Backward-compatible 12-argument constructor with a single optional {@code requiredMod}. */
    public GasProcessRecipe(
            String id,
            GasProcessMachine machine,
            String inputItemOrTag,
            int inputCount,
            String inputFluidOrTag,
            int inputFluidMb,
            String outputFluidId,
            int outputFluidMb,
            int euCost,
            int ticks,
            int nutritionMultiplierMb,
            String requiredMod) {
        this(
                id,
                machine,
                inputItemOrTag,
                inputCount,
                inputFluidOrTag,
                inputFluidMb,
                outputFluidId,
                outputFluidMb,
                euCost,
                ticks,
                nutritionMultiplierMb,
                requiredMod,
                List.of());
    }

    /** Returns {@code true} if {@link #inputItemOrTag()} refers to an item tag ({@code #ns:tag}). */
    public boolean isInputItemTag() {
        return inputItemOrTag.startsWith("#");
    }

    /** Returns the item tag ID without leading {@code '#'}, or empty if not a tag. */
    public String inputItemTagId() {
        return isInputItemTag() ? inputItemOrTag.substring(1).trim() : "";
    }

    /** Returns {@code true} if this recipe uses dynamic food nutrition instead of a fixed item/tag. */
    public boolean isFoodNutritionRecipe() {
        return inputItemOrTag.isEmpty() && nutritionMultiplierMb > 0;
    }

    /** Returns {@code true} if {@link #inputFluidOrTag()} refers to a fluid tag ({@code #ns:tag}). */
    public boolean isInputFluidTag() {
        return inputFluidOrTag.startsWith("#");
    }

    /** Returns the fluid tag ID without leading {@code '#'}, or empty if not a tag. */
    public String inputFluidTagId() {
        return isInputFluidTag() ? inputFluidOrTag.substring(1).trim() : "";
    }

    /** Returns {@code true} if this recipe specifies one or more required mods. */
    public boolean hasRequiredMod() {
        return !requiredMods.isEmpty();
    }

    /** Returns {@code true} if all {@link #requiredMods()} satisfy {@code isModLoaded}. */
    public boolean allRequiredModsLoaded(Predicate<String> isModLoaded) {
        if (requiredMods.isEmpty() || isModLoaded == null) {
            return true;
        }
        for (String mod : requiredMods) {
            if (!isModLoaded.test(mod)) {
                return false;
            }
        }
        return true;
    }

    /** Returns {@code true} if this recipe matches an exact item ID (neither tag nor wildcard food). */
    public boolean isExactInputItem() {
        return !inputItemOrTag.isEmpty() && !isInputItemTag();
    }

    /** Returns nominal base EU/t ({@code (double) euCost / ticks}). */
    public double baseEuPerTick() {
        return ticks > 0 ? (double) euCost / ticks : 0.0;
    }

    /** Computes output mB for the given food nutrition (or returns fixed {@link #outputFluidMb()}). */
    public int resolveOutputMb(int foodNutrition, int maxTankCapacityMb) {
        int raw;
        if (outputFluidMb > 0) {
            raw = outputFluidMb;
        } else if (foodNutrition > 0 && nutritionMultiplierMb > 0) {
            long scaled = (long) foodNutrition * nutritionMultiplierMb;
            raw = (int) Math.min(Integer.MAX_VALUE, scaled);
        } else {
            return 0;
        }
        return maxTankCapacityMb > 0 ? Math.min(maxTankCapacityMb, raw) : raw;
    }

    /** Tests whether an input item stack satisfies this recipe's item requirement. */
    public boolean matchesItem(
            String itemId,
            int count,
            int foodNutrition,
            Predicate<String> hasItemTag) {
        if (itemId == null || itemId.isEmpty() || count < inputCount) {
            return false;
        }
        if (isFoodNutritionRecipe()) {
            return foodNutrition > 0;
        }
        if (inputItemOrTag.isEmpty()) {
            return false;
        }
        if (isInputItemTag()) {
            return hasItemTag != null && hasItemTag.test(inputItemTagId());
        }
        return inputItemOrTag.equals(itemId);
    }

    /** Tests whether an input fluid matches this recipe's fluid requirement. */
    public boolean matchesFluid(
            String fluidId, String commonTagNamespace, Predicate<String> hasFluidTag) {
        if (inputFluidMb <= 0 || inputFluidOrTag.isEmpty()) {
            return true;
        }
        if (fluidId == null || fluidId.isEmpty()) {
            return false;
        }
        if (isInputFluidTag()) {
            return hasFluidTag != null && hasFluidTag.test(inputFluidTagId());
        }
        if (inputFluidOrTag.equals(fluidId)) {
            return true;
        }
        // Standard water and culture-medium common tag compatibility.
        if (hasFluidTag != null && commonTagNamespace != null && !commonTagNamespace.isEmpty()) {
            if (EceraIds.MINECRAFT_WATER_ID.equals(inputFluidOrTag)) {
                return hasFluidTag.test("minecraft:water")
                        || hasFluidTag.test(EceraIds.commonTag(commonTagNamespace, EceraIds.COMMON_TAG_WATER));
            }
            if (EceraIds.CULTURE_MEDIUM_ID.equals(inputFluidOrTag)) {
                return hasFluidTag.test(
                        EceraIds.commonTag(commonTagNamespace, EceraIds.COMMON_TAG_CULTURE_MEDIUM));
            }
        }
        return false;
    }

    private static List<String> normalizeRequiredMods(String single, List<String> many) {
        Set<String> mods = new LinkedHashSet<>();
        if (single != null && !single.isBlank()) {
            mods.add(single.trim());
        }
        if (many != null) {
            for (String m : many) {
                if (m != null && !m.isBlank()) {
                    mods.add(m.trim());
                }
            }
        }
        return mods.isEmpty() ? List.of() : List.copyOf(mods);
    }
}
