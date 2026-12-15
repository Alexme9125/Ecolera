package com.ecolera.ecera.common.gas;

import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.config.EceraIds;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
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
            EceraConfigDefaults.WATER_GAS_FE_PER_BUCKET,
            EceraConfigDefaults.WATER_GAS_GEN_FE_PER_TICK,
            EceraConfigDefaults.GAS_FURNACE_MB_PER_ITEM,
            "gui.ecera.gas.water_gas",
            ""
    );

    public static final GasFuelDefinition NATURAL_GAS = new GasFuelDefinition(
            EceraIds.NATURAL_GAS_ID,
            EceraIds.NATURAL_GAS_ID,
            "",
            EceraConfigDefaults.NATURAL_GAS_FE_PER_BUCKET,
            EceraConfigDefaults.NATURAL_GAS_GEN_FE_PER_TICK,
            EceraConfigDefaults.GAS_FURNACE_MB_PER_ITEM,
            "gui.ecera.gas.natural_gas",
            ""
    );

    public static final GasFuelDefinition BIOGAS = new GasFuelDefinition(
            EceraIds.MHERA_BIOGAS_ID,
            EceraIds.MHERA_BIOGAS_ID,
            "",
            EceraConfigDefaults.BIOGAS_FE_PER_BUCKET,
            EceraConfigDefaults.BIOGAS_GEN_FE_PER_TICK,
            EceraConfigDefaults.GAS_FURNACE_MB_PER_ITEM,
            "gui.ecera.gas.biogas",
            ""
    );

    public static final GasFuelDefinition HYDROGEN = new GasFuelDefinition(
            EceraIds.MHERA_HYDROGEN_ID,
            EceraIds.MHERA_HYDROGEN_ID,
            "",
            EceraConfigDefaults.HYDROGEN_FE_PER_BUCKET,
            EceraConfigDefaults.HYDROGEN_GEN_FE_PER_TICK,
            EceraConfigDefaults.HYDROGEN_FURNACE_MB_PER_ITEM,
            "gui.ecera.gas.hydrogen",
            ""
    );

    /** Shared default registry pre-populated with Ecolera's built-in gas fuels. */
    public static final GasFuelRegistry DEFAULT = new GasFuelRegistry();

    private final Map<String, GasFuelDefinition> builtIn = new LinkedHashMap<>();
    private final Map<String, GasFuelDefinition> addonEntries = new LinkedHashMap<>();
    private final Map<String, GasFuelDefinition> datapackEntries = new LinkedHashMap<>();

    private record Snapshot(
            List<GasFuelDefinition> all,
            List<GasFuelDefinition> byPriority,
            Map<String, GasFuelDefinition> byId,
            Map<String, GasFuelDefinition> byFluidId) {}

    private volatile Snapshot snapshot;
    private Set<String> reportedConflicts = Set.of();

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
        return snapshot.all();
    }

    /** Looks up a fuel definition by its unique definition ID. */
    public Optional<GasFuelDefinition> byId(String id) {
        if (id == null || id.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(snapshot.byId().get(id));
    }

    /** Looks up a fuel definition by exact canonical fluid ID. */
    public Optional<GasFuelDefinition> byFluidId(String fluidId) {
        if (fluidId == null || fluidId.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(snapshot.byFluidId().get(fluidId));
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
        List<GasFuelDefinition> current = snapshot.all();
        for (int i = 0; i < current.size(); i++) {
            if (id.equals(current.get(i).id())) {
                return i;
            }
        }
        return -1;
    }

    /** Returns the definition at {@code index} in {@link #all()}, or {@code null} if out of range. */
    public GasFuelDefinition byIndex(int index) {
        List<GasFuelDefinition> current = snapshot.all();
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
        Snapshot active = snapshot;
        GasFuelDefinition exact = active.byFluidId().get(fluidId);
        if (exact != null) {
            return Optional.of(new ResolvedGasFuel(exact, fluidId));
        }
        if (hasFluidTag != null) {
            // Check specific tags first (excluding the generic ecera:gas_fuel catch-all).
            for (GasFuelDefinition def : active.byPriority()) {
                if (!EceraIds.TAG_GAS_FUEL.equals(def.fluidTag())
                        && def.matchesFluidTag(commonTagNamespace, hasFluidTag)) {
                    return Optional.of(new ResolvedGasFuel(def, fluidId));
                }
            }
            // Then check any definition explicitly keyed on ecera:gas_fuel.
            for (GasFuelDefinition def : active.byPriority()) {
                if (EceraIds.TAG_GAS_FUEL.equals(def.fluidTag())
                        && def.matchesFluidTag(commonTagNamespace, hasFluidTag)) {
                    return Optional.of(new ResolvedGasFuel(def, fluidId));
                }
            }
            // Finally, honor generic #ecera:gas_fuel tag while preserving the original fluidId.
            if (hasFluidTag.test(EceraIds.TAG_GAS_FUEL)) {
                GasFuelDefinition baseWaterGas = active.byId().getOrDefault(WATER_GAS.id(), WATER_GAS);
                GasFuelDefinition preserved = new GasFuelDefinition(
                        fluidId,
                        fluidId,
                        EceraIds.TAG_GAS_FUEL,
                        baseWaterGas.fePerBucket(),
                        baseWaterGas.fePerTick(),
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
        Snapshot active = snapshot;
        if (definitionId != null && !definitionId.isEmpty()) {
            GasFuelDefinition found = active.byId().get(definitionId);
            if (found != null) {
                return found;
            }
        }
        if (storedFluidId != null && !storedFluidId.isEmpty()) {
            GasFuelDefinition found = active.byFluidId().get(storedFluidId);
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

        // Keep the public index order stable. Lookups instead use the most specific match
        // and then the source priority, even if a pack reuses an older definition ID.
        var priority = new ArrayList<GasFuelDefinition>();
        var exact = new LinkedHashMap<String, GasFuelDefinition>();
        Set<String> seenIds = new HashSet<>();
        Set<String> conflicts = new HashSet<>();
        for (var layer : List.of(datapackEntries, addonEntries, builtIn)) {
            var layerKeys = new LinkedHashMap<String, String>();
            for (var def : layer.values()) {
                if (!seenIds.add(def.id())) continue;
                priority.add(def);
                if (!def.fluidId().isEmpty()) {
                    exact.putIfAbsent(def.fluidId(), def);
                    checkConflict(layerKeys, conflicts, def.fluidId(), def.id());
                }
                if (!def.fluidTag().isEmpty()) {
                    checkConflict(layerKeys, conflicts, "#" + def.fluidTag(), def.id());
                }
            }
        }
        reportedConflicts = conflicts;
        snapshot = new Snapshot(List.copyOf(merged.values()), List.copyOf(priority),
                Map.copyOf(merged), Map.copyOf(exact));
    }

    private void checkConflict(Map<String, String> keys, Set<String> conflicts, String key, String id) {
        var first = keys.putIfAbsent(key, id);
        if (first == null) return;
        String message = "Conflicting gas fuels for " + key + " in the same source. Keeping "
                + first + " ahead of " + id;
        if (conflicts.add(message) && !reportedConflicts.contains(message)) {
            System.getLogger(GasFuelRegistry.class.getName()).log(System.Logger.Level.WARNING, message);
        }
    }
}
