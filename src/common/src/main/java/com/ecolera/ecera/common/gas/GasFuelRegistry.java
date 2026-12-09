package com.ecolera.ecera.common.gas;

import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.config.EceraIds;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Thread-safe open registry for combustible gas fuels accepted by Ecolera's Gas Generator and
 * Gas Furnace.
 *
 * <p>Precedence order when resolving a fluid:
 * <ol>
 *     <li>Datapack overrides ({@code data/<ns>/ecera_gas_fuels/*.json})</li>
 *     <li>Addon-registered fuels ({@link #registerAddon(GasFuelDefinition)})</li>
 *     <li>Built-in fuels ({@link #WATER_GAS}, {@link #NATURAL_GAS}, {@link #BIOGAS})</li>
 *     <li>Generic {@code #ecera:gas_fuel} tag fallback — strictly preserving the caller's original
 *         {@code fluidId} via {@link ResolvedGasFuel}</li>
 * </ol>
 */
public final class GasFuelRegistry {

    public static final GasFuelDefinition WATER_GAS = new GasFuelDefinition(
            EceraIds.WATER_GAS_ID,
            EceraIds.WATER_GAS_ID,
            "",
            EceraConfigDefaults.WATER_GAS_EU_PER_BUCKET,
            EceraConfigDefaults.WATER_GAS_GEN_EU_PER_TICK,
            EceraConfigDefaults.GAS_FURNACE_MB_PER_ITEM,
            "gui.ecera.gas.water_gas",
            ""
    );

    public static final GasFuelDefinition NATURAL_GAS = new GasFuelDefinition(
            EceraIds.NATURAL_GAS_ID,
            EceraIds.NATURAL_GAS_ID,
            "",
            EceraConfigDefaults.NATURAL_GAS_EU_PER_BUCKET,
            EceraConfigDefaults.NATURAL_GAS_GEN_EU_PER_TICK,
            EceraConfigDefaults.GAS_FURNACE_MB_PER_ITEM,
            "gui.ecera.gas.natural_gas",
            ""
    );

    public static final GasFuelDefinition BIOGAS = new GasFuelDefinition(
            EceraIds.MHERA_BIOGAS_ID,
            EceraIds.MHERA_BIOGAS_ID,
            "",
            EceraConfigDefaults.BIOGAS_EU_PER_BUCKET,
            EceraConfigDefaults.BIOGAS_GEN_EU_PER_TICK,
            EceraConfigDefaults.GAS_FURNACE_MB_PER_ITEM,
            "gui.ecera.gas.biogas",
            ""
    );

    public static final GasFuelDefinition HYDROGEN = new GasFuelDefinition(
            EceraIds.MHERA_HYDROGEN_ID,
            EceraIds.MHERA_HYDROGEN_ID,
            "",
            EceraConfigDefaults.HYDROGEN_EU_PER_BUCKET,
            EceraConfigDefaults.HYDROGEN_GEN_EU_PER_TICK,
            EceraConfigDefaults.HYDROGEN_FURNACE_MB_PER_ITEM,
            "gui.ecera.gas.hydrogen",
            ""
    );

    /** Shared default registry pre-populated with Ecolera's built-in gas fuels. */
    public static final GasFuelRegistry DEFAULT = new GasFuelRegistry();

    private final Map<String, GasFuelDefinition> builtIn = new LinkedHashMap<>();
    private final Map<String, GasFuelDefinition> addonEntries = new LinkedHashMap<>();
    private final Map<String, GasFuelDefinition> datapackEntries = new LinkedHashMap<>();

    private volatile List<GasFuelDefinition> snapshot = List.of();
    private volatile Map<String, GasFuelDefinition> byId = Map.of();
    private volatile Map<String, GasFuelDefinition> byFluidId = Map.of();

    public GasFuelRegistry() {
        builtIn.put(WATER_GAS.id(), WATER_GAS);
        builtIn.put(NATURAL_GAS.id(), NATURAL_GAS);
        builtIn.put(BIOGAS.id(), BIOGAS);
        builtIn.put(HYDROGEN.id(), HYDROGEN);
        rebuildLocked();
    }

    /**
     * Registers an addon-supplied gas fuel definition that persists across datapack reloads.
     *
     * @param definition immutable fuel definition
     * @return the registered definition
     */
    public synchronized GasFuelDefinition registerAddon(GasFuelDefinition definition) {
        Objects.requireNonNull(definition, "definition");
        addonEntries.put(definition.id(), definition);
        rebuildLocked();
        return definition;
    }

    /** Removes a previously registered addon entry by ID (primarily for testing). */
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

    /** Clears all addon-registered entries (primarily for unit tests). */
    public synchronized void clearAddons() {
        addonEntries.clear();
        rebuildLocked();
    }

    /**
     * Replaces all datapack-loaded fuel definitions while preserving built-in and addon entries.
     * Entries whose {@link GasFuelDefinition#requiredMods()} are not all loaded are skipped silently.
     */
    public synchronized void replaceDatapackEntries(
            Collection<GasFuelDefinition> entries, Predicate<String> isModLoaded) {
        replaceDatapackEntries(entries, isModLoaded, null);
    }

    /**
     * Replaces all datapack-loaded fuel definitions while applying both {@code required_mods} and
     * an optional registry-existence filter once at load/reload time.
     */
    public synchronized void replaceDatapackEntries(
            Collection<GasFuelDefinition> entries,
            Predicate<String> isModLoaded,
            Predicate<GasFuelDefinition> existenceFilter) {
        datapackEntries.clear();
        Predicate<String> modCheck = isModLoaded != null ? isModLoaded : mod -> true;
        if (entries != null) {
            for (GasFuelDefinition def : entries) {
                if (def == null) {
                    continue;
                }
                if (!def.allRequiredModsLoaded(modCheck)) {
                    continue;
                }
                if (existenceFilter != null && !existenceFilter.test(def)) {
                    continue;
                }
                datapackEntries.put(def.id(), def);
            }
        }
        rebuildLocked();
    }

    /** Returns an unmodifiable snapshot of all active gas fuel definitions in deterministic order. */
    public List<GasFuelDefinition> all() {
        return snapshot;
    }

    /** Looks up a fuel definition by its unique definition ID. */
    public Optional<GasFuelDefinition> byId(String id) {
        if (id == null || id.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(byId.get(id));
    }

    /** Looks up a fuel definition by exact canonical fluid ID. */
    public Optional<GasFuelDefinition> byFluidId(String fluidId) {
        if (fluidId == null || fluidId.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(byFluidId.get(fluidId));
    }

    /** Returns the active definition corresponding to a legacy {@link GasFuelSpec}. */
    public GasFuelDefinition forLegacySpec(GasFuelSpec spec) {
        Objects.requireNonNull(spec, "spec");
        return byId(spec.fluidId()).orElseGet(spec::toDefinition);
    }

    /** Returns the 0-based index of a definition ID in {@link #all()}, or {@code -1} if absent. */
    public int indexOf(String id) {
        if (id == null || id.isEmpty()) {
            return -1;
        }
        List<GasFuelDefinition> current = snapshot;
        for (int i = 0; i < current.size(); i++) {
            if (id.equals(current.get(i).id())) {
                return i;
            }
        }
        return -1;
    }

    /** Returns the definition at {@code index} in {@link #all()}, or {@code null} if out of range. */
    public GasFuelDefinition byIndex(int index) {
        List<GasFuelDefinition> current = snapshot;
        return index >= 0 && index < current.size() ? current.get(index) : null;
    }

    /**
     * Resolves an arbitrary fluid ID against this registry, strictly preserving {@code fluidId} in
     * the returned {@link ResolvedGasFuel}.
     *
     * <p>Matching order:
     * <ol>
     *     <li>Exact {@code fluidId} match in active definitions</li>
     *     <li>Specific {@code fluidTag} (or built-in common tag) match in active definitions</li>
     *     <li>Generic {@code #ecera:gas_fuel} tag fallback returning Water Gas burn rates with the
     *         <strong>original</strong> {@code fluidId} intact</li>
     * </ol>
     */
    public Optional<ResolvedGasFuel> resolve(
            String fluidId, String commonTagNamespace, Predicate<String> hasFluidTag) {
        if (fluidId == null || fluidId.isBlank()) {
            return Optional.empty();
        }
        GasFuelDefinition exact = byFluidId.get(fluidId);
        if (exact != null) {
            return Optional.of(new ResolvedGasFuel(exact, fluidId));
        }
        if (hasFluidTag != null) {
            // Check specific tags first (excluding the generic ecera:gas_fuel catch-all).
            for (GasFuelDefinition def : snapshot) {
                if (!EceraIds.TAG_GAS_FUEL.equals(def.fluidTag())
                        && def.matchesFluidTag(commonTagNamespace, hasFluidTag)) {
                    return Optional.of(new ResolvedGasFuel(def, fluidId));
                }
            }
            // Then check any definition explicitly keyed on ecera:gas_fuel.
            for (GasFuelDefinition def : snapshot) {
                if (EceraIds.TAG_GAS_FUEL.equals(def.fluidTag())
                        && def.matchesFluidTag(commonTagNamespace, hasFluidTag)) {
                    return Optional.of(new ResolvedGasFuel(def, fluidId));
                }
            }
            // Finally, honor generic #ecera:gas_fuel tag while preserving the original fluidId.
            if (hasFluidTag.test(EceraIds.TAG_GAS_FUEL)) {
                GasFuelDefinition baseWaterGas = byId.getOrDefault(WATER_GAS.id(), WATER_GAS);
                GasFuelDefinition preserved = new GasFuelDefinition(
                        fluidId,
                        fluidId,
                        EceraIds.TAG_GAS_FUEL,
                        baseWaterGas.euPerBucket(),
                        baseWaterGas.euPerTick(),
                        baseWaterGas.furnaceMbPerItem(),
                        "",
                        "");
                return Optional.of(new ResolvedGasFuel(preserved, fluidId));
            }
        }
        return Optional.empty();
    }

    /**
     * Resolves a persisted fuel ID or fluid ID back to a {@link GasFuelDefinition} (even for
     * generic {@code #ecera:gas_fuel} fluids whose definition was synthesized dynamically).
     */
    public GasFuelDefinition resolveOrFallback(String storedFluidId, String definitionId) {
        if (definitionId != null && !definitionId.isEmpty()) {
            GasFuelDefinition found = byId.get(definitionId);
            if (found != null) {
                return found;
            }
        }
        if (storedFluidId != null && !storedFluidId.isEmpty()) {
            GasFuelDefinition found = byFluidId.get(storedFluidId);
            if (found != null) {
                return found;
            }
            return GasFuelDefinition.tagFallbackFor(storedFluidId);
        }
        return null;
    }

    private void rebuildLocked() {
        Map<String, GasFuelDefinition> merged = new LinkedHashMap<>(builtIn);
        merged.putAll(addonEntries);
        merged.putAll(datapackEntries);

        List<GasFuelDefinition> ordered = Collections.unmodifiableList(new ArrayList<>(merged.values()));
        Map<String, GasFuelDefinition> idMap = new LinkedHashMap<>(merged);
        Map<String, GasFuelDefinition> fluidMap = new LinkedHashMap<>();
        for (GasFuelDefinition def : ordered) {
            if (!def.fluidId().isEmpty()) {
                fluidMap.put(def.fluidId(), def);
            }
        }
        this.snapshot = ordered;
        this.byId = Collections.unmodifiableMap(idMap);
        this.byFluidId = Collections.unmodifiableMap(fluidMap);
    }
}
