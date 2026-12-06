package com.ecolera.ecera.common.gas;

import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.config.EceraIds;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Thread-safe open recipe registry for the Water Gas Machine, Culture Incubator, and Organic
 * Fermenter.
 *
 * <p>Pre-populated with Ecolera's three canonical default processes, extensible via Java API
 * ({@link #registerAddon(GasProcessRecipe)}) and optional datapack JSON files
 * ({@code data/<ns>/ecera_gas_recipes/*.json}).
 */
public final class GasProcessRegistry {

    public static final GasProcessRecipe DEFAULT_WATER_GAS = new GasProcessRecipe(
            EceraIds.MOD_ID + ":water_gas_default",
            GasProcessMachine.WATER_GAS_MACHINE,
            "mhera:coal_dust",
            1,
            EceraIds.MINECRAFT_WATER_ID,
            EceraConfigDefaults.WATER_GAS_WATER_PER_OP_MB,
            EceraIds.WATER_GAS_ID,
            EceraConfigDefaults.WATER_GAS_OUTPUT_PER_OP_MB,
            EceraConfigDefaults.WATER_GAS_EU_PER_OP,
            EceraConfigDefaults.WATER_GAS_TICKS_PER_OP,
            0,
            ""
    );

    public static final GasProcessRecipe DEFAULT_CULTURE_INCUBATOR = new GasProcessRecipe(
            EceraIds.MOD_ID + ":culture_incubator_default",
            GasProcessMachine.CULTURE_INCUBATOR,
            "#" + EceraIds.TAG_CULTURE_NUTRIENTS,
            1,
            EceraIds.MINECRAFT_WATER_ID,
            EceraConfigDefaults.CULTURE_INCUBATOR_WATER_PER_OP_MB,
            EceraIds.CULTURE_MEDIUM_ID,
            EceraConfigDefaults.CULTURE_INCUBATOR_OUTPUT_PER_OP_MB,
            EceraConfigDefaults.CULTURE_INCUBATOR_EU_PER_OP,
            EceraConfigDefaults.CULTURE_INCUBATOR_TICKS_PER_OP,
            0,
            ""
    );

    public static final GasProcessRecipe DEFAULT_ORGANIC_FERMENTER = new GasProcessRecipe(
            EceraIds.MOD_ID + ":organic_fermenter_default",
            GasProcessMachine.ORGANIC_FERMENTER,
            "",
            1,
            EceraIds.CULTURE_MEDIUM_ID,
            EceraConfigDefaults.ORGANIC_FERMENTER_CULTURE_PER_OP_MB,
            EceraIds.MHERA_BIOGAS_ID,
            0,
            EceraConfigDefaults.ORGANIC_FERMENTER_EU_PER_OP,
            EceraConfigDefaults.ORGANIC_FERMENTER_TICKS_PER_OP,
            EceraConfigDefaults.ORGANIC_FERMENTER_BIOGAS_PER_NUTRITION_MB,
            ""
    );

    /** Shared default registry pre-populated with Ecolera's built-in gas processes. */
    public static final GasProcessRegistry DEFAULT = new GasProcessRegistry();

    private final Map<String, GasProcessRecipe> builtIn = new LinkedHashMap<>();
    private final Map<String, GasProcessRecipe> addonEntries = new LinkedHashMap<>();
    private final Map<String, GasProcessRecipe> datapackEntries = new LinkedHashMap<>();

    private volatile List<GasProcessRecipe> snapshot = List.of();
    private volatile Map<String, GasProcessRecipe> byId = Map.of();
    private volatile Map<GasProcessMachine, List<GasProcessRecipe>> byMachine = Map.of();

    public GasProcessRegistry() {
        builtIn.put(DEFAULT_WATER_GAS.id(), DEFAULT_WATER_GAS);
        builtIn.put(DEFAULT_CULTURE_INCUBATOR.id(), DEFAULT_CULTURE_INCUBATOR);
        builtIn.put(DEFAULT_ORGANIC_FERMENTER.id(), DEFAULT_ORGANIC_FERMENTER);
        rebuildLocked();
    }

    /** Registers an addon process recipe that persists across datapack reloads. */
    public synchronized GasProcessRecipe registerAddon(GasProcessRecipe recipe) {
        Objects.requireNonNull(recipe, "recipe");
        addonEntries.put(recipe.id(), recipe);
        rebuildLocked();
        return recipe;
    }

    /** Unregisters an addon recipe by ID (primarily for unit tests). */
    public synchronized boolean unregisterAddon(String id) {
        if (id == null) {
            return false;
        }
        boolean removed = addonEntries.remove(id) != null;
        if (removed) {
            rebuildLocked();
        }
        return removed;
    }

    /** Clears all addon recipes (primarily for unit tests). */
    public synchronized void clearAddons() {
        addonEntries.clear();
        rebuildLocked();
    }

    /**
     * Replaces all datapack-loaded process recipes while preserving built-in and addon entries.
     * Recipes whose {@link GasProcessRecipe#requiredMod()} is not loaded are skipped silently.
     */
    public synchronized void replaceDatapackEntries(
            Collection<GasProcessRecipe> entries, Predicate<String> isModLoaded) {
        datapackEntries.clear();
        Predicate<String> modCheck = isModLoaded != null ? isModLoaded : mod -> true;
        if (entries != null) {
            for (GasProcessRecipe recipe : entries) {
                if (recipe == null) {
                    continue;
                }
                if (recipe.hasRequiredMod() && !modCheck.test(recipe.requiredMod())) {
                    continue;
                }
                datapackEntries.put(recipe.id(), recipe);
            }
        }
        rebuildLocked();
    }

    /** Returns an unmodifiable snapshot of all registered gas process recipes. */
    public List<GasProcessRecipe> all() {
        return snapshot;
    }

    /** Returns all registered recipes for a specific {@link GasProcessMachine}. */
    public List<GasProcessRecipe> byMachine(GasProcessMachine machine) {
        Objects.requireNonNull(machine, "machine");
        return byMachine.getOrDefault(machine, List.of());
    }

    /** Looks up a recipe by its unique ID. */
    public Optional<GasProcessRecipe> byId(String id) {
        if (id == null || id.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(byId.get(id));
    }

    /**
     * Tests whether any registered recipe for {@code machine} accepts the given input item
     * (ignoring stack count so single-item slot validation works).
     */
    public boolean acceptsInputItem(
            GasProcessMachine machine,
            String itemId,
            int foodNutrition,
            Predicate<String> hasItemTag) {
        if (itemId == null || itemId.isEmpty()) {
            return false;
        }
        for (GasProcessRecipe recipe : byMachine(machine)) {
            if (recipe.matchesItem(itemId, Math.max(1, recipe.inputCount()), foodNutrition, hasItemTag)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Finds the first matching recipe for {@code machine} given an input item stack.
     * Explicit item/tag recipes always take precedence over wildcard food-nutrition recipes.
     */
    public Optional<GasProcessRecipe> matchItem(
            GasProcessMachine machine,
            String itemId,
            int count,
            int foodNutrition,
            Predicate<String> hasItemTag) {
        GasProcessRecipe nutritionFallback = null;
        for (GasProcessRecipe recipe : byMachine(machine)) {
            if (recipe.isFoodNutritionRecipe()) {
                if (nutritionFallback == null && recipe.matchesItem(itemId, count, foodNutrition, hasItemTag)) {
                    nutritionFallback = recipe;
                }
            } else if (recipe.matchesItem(itemId, count, foodNutrition, hasItemTag)) {
                return Optional.of(recipe);
            }
        }
        return Optional.ofNullable(nutritionFallback);
    }

    /**
     * Finds the first matching recipe for {@code machine} given both item and fluid inputs.
     * Explicit item/tag recipes always take precedence over wildcard food-nutrition recipes.
     */
    public Optional<GasProcessRecipe> match(
            GasProcessMachine machine,
            String itemId,
            int count,
            int foodNutrition,
            Predicate<String> hasItemTag,
            String fluidId,
            String commonTagNamespace,
            Predicate<String> hasFluidTag) {
        GasProcessRecipe nutritionFallback = null;
        for (GasProcessRecipe recipe : byMachine(machine)) {
            if (!recipe.matchesFluid(fluidId, commonTagNamespace, hasFluidTag)) {
                continue;
            }
            if (recipe.isFoodNutritionRecipe()) {
                if (nutritionFallback == null && recipe.matchesItem(itemId, count, foodNutrition, hasItemTag)) {
                    nutritionFallback = recipe;
                }
            } else if (recipe.matchesItem(itemId, count, foodNutrition, hasItemTag)) {
                return Optional.of(recipe);
            }
        }
        return Optional.ofNullable(nutritionFallback);
    }

    private void rebuildLocked() {
        Map<String, GasProcessRecipe> merged = new LinkedHashMap<>(builtIn);
        merged.putAll(addonEntries);
        merged.putAll(datapackEntries);

        List<GasProcessRecipe> ordered = Collections.unmodifiableList(new ArrayList<>(merged.values()));
        Map<GasProcessMachine, List<GasProcessRecipe>> grouped = new EnumMap<>(GasProcessMachine.class);
        for (GasProcessMachine machine : GasProcessMachine.values()) {
            grouped.put(machine, new ArrayList<>());
        }
        for (GasProcessRecipe recipe : ordered) {
            grouped.get(recipe.machine()).add(recipe);
        }
        Map<GasProcessMachine, List<GasProcessRecipe>> immutableGrouped = new EnumMap<>(GasProcessMachine.class);
        for (var entry : grouped.entrySet()) {
            immutableGrouped.put(entry.getKey(), Collections.unmodifiableList(entry.getValue()));
        }

        this.snapshot = ordered;
        this.byId = Collections.unmodifiableMap(new LinkedHashMap<>(merged));
        this.byMachine = Collections.unmodifiableMap(immutableGrouped);
    }
}
