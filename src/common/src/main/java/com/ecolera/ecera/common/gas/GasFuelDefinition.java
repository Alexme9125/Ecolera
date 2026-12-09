package com.ecolera.ecera.common.gas;

import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.config.EceraIds;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Open, immutable definition of a combustible gas fuel accepted by Ecolera's Gas Generator and
 * Gas Furnace.
 *
 * <p>Built-in fuels ({@link GasFuelSpec#WATER_GAS}, {@link GasFuelSpec#NATURAL_GAS},
 * {@link GasFuelSpec#BIOGAS}, {@link GasFuelSpec#HYDROGEN}) are pre-populated in
 * {@link GasFuelRegistry#DEFAULT}, while addon mods and datapacks
 * ({@code data/<ns>/ecera_gas_fuels/*.json}) can register additional fuels without modifying
 * Ecolera.
 *
 * @param id               unique namespaced definition ID (e.g. {@code "ecera:water_gas"})
 * @param fluidId          canonical fluid registry ID (e.g. {@code "ecera:water_gas"}), may be empty for tag-only entries
 * @param fluidTag         optional fluid tag ID without leading {@code '#'} (e.g. {@code "c:hydrogen"}), may be empty
 * @param euPerBucket      total EU produced per 1,000 mB (1 bucket) in the Gas Generator ({@code > 0})
 * @param euPerTick        nominal output rate in EU/t in the Gas Generator ({@code > 0})
 * @param furnaceMbPerItem mB consumed per smelted item in the Gas Furnace ({@code 0} = inherit furnace default)
 * @param displayNameKey   optional translation key for UI/JEI/EMI display (empty = derive from fluid registry)
 * @param requiredMod      optional primary mod ID required for this definition to activate (empty = always active)
 * @param requiredMods     immutable list of all mod IDs required for this definition to activate
 */
public record GasFuelDefinition(
        String id,
        String fluidId,
        String fluidTag,
        int euPerBucket,
        int euPerTick,
        int furnaceMbPerItem,
        String displayNameKey,
        String requiredMod,
        List<String> requiredMods
) {

    public GasFuelDefinition {
        Objects.requireNonNull(id, "id");
        if (id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        fluidId = fluidId == null ? "" : fluidId.trim();
        fluidTag = normalizeTag(fluidTag);
        if (fluidId.isEmpty() && fluidTag.isEmpty()) {
            throw new IllegalArgumentException("At least one of fluidId or fluidTag must be non-empty");
        }
        if (euPerBucket <= 0) {
            throw new IllegalArgumentException("euPerBucket must be > 0");
        }
        if (euPerTick <= 0) {
            throw new IllegalArgumentException("euPerTick must be > 0");
        }
        if (furnaceMbPerItem < 0) {
            throw new IllegalArgumentException("furnaceMbPerItem must be >= 0");
        }
        displayNameKey = displayNameKey == null ? "" : displayNameKey.trim();
        requiredMods = normalizeRequiredMods(requiredMod, requiredMods);
        requiredMod = requiredMods.isEmpty() ? "" : requiredMods.get(0);
    }

    /** Backward-compatible 8-argument constructor with a single optional {@code requiredMod}. */
    public GasFuelDefinition(
            String id,
            String fluidId,
            String fluidTag,
            int euPerBucket,
            int euPerTick,
            int furnaceMbPerItem,
            String displayNameKey,
            String requiredMod) {
        this(
                id,
                fluidId,
                fluidTag,
                euPerBucket,
                euPerTick,
                furnaceMbPerItem,
                displayNameKey,
                requiredMod,
                List.of());
    }

    /** Returns exact EU generated per 1 mB of this fuel ({@code euPerBucket / 1000.0}). */
    public double euPerMb() {
        return euPerBucket / 1_000.0;
    }

    /** Returns nominal mB consumed per tick at full generator output. */
    public double mbPerTick() {
        return euPerTick / euPerMb();
    }

    /**
     * Resolves the Gas Furnace mB-per-item cost for this fuel given the furnace's configured
     * default cost.
     *
     * <p>If this fuel specifies an explicit custom {@link #furnaceMbPerItem()} different from the
     * standard 50 mB default, that fuel-specific rate takes precedence; otherwise the furnace's
     * configured {@code furnaceDefaultMb} applies.
     */
    public int resolvedFurnaceMbPerItem(int furnaceDefaultMb) {
        int safeDefault = Math.max(1, furnaceDefaultMb);
        if (furnaceMbPerItem <= 0) {
            return safeDefault;
        }
        if (safeDefault != EceraConfigDefaults.GAS_FURNACE_MB_PER_ITEM
                && furnaceMbPerItem == EceraConfigDefaults.GAS_FURNACE_MB_PER_ITEM) {
            return safeDefault;
        }
        return furnaceMbPerItem;
    }

    /** Returns {@code true} if this definition specifies one or more required mods. */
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

    /** Returns {@code true} if this definition specifies a non-empty translation key. */
    public boolean hasDisplayNameKey() {
        return !displayNameKey.isEmpty();
    }

    /** Returns the matching built-in {@link GasFuelSpec}, or {@code null} for custom/addon fuels. */
    public GasFuelSpec legacySpec() {
        if (!fluidId.isEmpty()) {
            var byFluid = GasFuelSpec.byFluidId(fluidId);
            if (byFluid.isPresent()) {
                return byFluid.get();
            }
        }
        if (EceraIds.WATER_GAS_ID.equals(id) || "water_gas".equals(id)) {
            return GasFuelSpec.WATER_GAS;
        }
        if (EceraIds.NATURAL_GAS_ID.equals(id) || "natural_gas".equals(id)) {
            return GasFuelSpec.NATURAL_GAS;
        }
        if (EceraIds.MHERA_BIOGAS_ID.equals(id) || "biogas".equals(id)) {
            return GasFuelSpec.BIOGAS;
        }
        if (EceraIds.MHERA_HYDROGEN_ID.equals(id) || "hydrogen".equals(id)) {
            return GasFuelSpec.HYDROGEN;
        }
        return null;
    }

    /**
     * Checks whether this definition matches a candidate fluid strictly by exact {@link #fluidId()}.
     */
    public boolean matchesExactFluid(String candidateFluidId) {
        return !fluidId.isEmpty() && fluidId.equals(candidateFluidId);
    }

    /**
     * Checks whether this definition matches a candidate fluid by its configured {@link #fluidTag()}
     * (and for built-in fuels, their platform-neutral common fluid tag path).
     */
    public boolean matchesFluidTag(String commonTagNamespace, Predicate<String> hasFluidTag) {
        if (hasFluidTag == null) {
            return false;
        }
        if (!fluidTag.isEmpty() && hasFluidTag.test(fluidTag)) {
            return true;
        }
        GasFuelSpec legacy = legacySpec();
        if (legacy != null && commonTagNamespace != null && !commonTagNamespace.isEmpty()) {
            return hasFluidTag.test(EceraIds.commonTag(commonTagNamespace, legacy.commonTagPath()));
        }
        return false;
    }

    /** Returns a copy of this definition with updated generator EU/bucket and EU/t values. */
    public GasFuelDefinition withGeneratorStats(int newEuPerBucket, int newEuPerTick) {
        return new GasFuelDefinition(
                id,
                fluidId,
                fluidTag,
                newEuPerBucket,
                newEuPerTick,
                furnaceMbPerItem,
                displayNameKey,
                requiredMod,
                requiredMods);
    }

    /**
     * Creates a fallback {@link GasFuelDefinition} preserving an arbitrary third-party fluid ID
     * tagged {@code #ecera:gas_fuel} with Water Gas burn parameters.
     */
    public static GasFuelDefinition tagFallbackFor(String actualFluidId) {
        Objects.requireNonNull(actualFluidId, "actualFluidId");
        if (actualFluidId.isBlank()) {
            throw new IllegalArgumentException("actualFluidId must not be blank");
        }
        return new GasFuelDefinition(
                actualFluidId,
                actualFluidId,
                EceraIds.TAG_GAS_FUEL,
                EceraConfigDefaults.WATER_GAS_EU_PER_BUCKET,
                EceraConfigDefaults.WATER_GAS_GEN_EU_PER_TICK,
                EceraConfigDefaults.GAS_FURNACE_MB_PER_ITEM,
                "",
                "");
    }

    private static String normalizeTag(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        return trimmed.startsWith("#") ? trimmed.substring(1).trim() : trimmed;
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
