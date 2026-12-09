package com.ecolera.ecera.common.kinetic;

import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.config.EceraIds;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Thread-safe open registry of {@link EceraRotorDefinition} entries supported by Ecolera's
 * Advanced Wind &amp; Water Kinetic Generators.
 *
 * <p>Pre-populated with the five built-in Machinera rotors and open to addon registration via
 * {@link #register(EceraRotorDefinition)}. Also exposes
 * {@link #registerExternalResolver(Function)} as the Phase 3A bridge point for delegating to
 * Machinera's shared {@code RotorRegistry} once available.
 */
public final class EceraRotorRegistry {

    public static final EceraRotorDefinition WOOD = new EceraRotorDefinition(
            EceraIds.MHERA_WOODEN_ROTOR,
            EceraIds.MHERA_WOODEN_ROTOR,
            RotorSpec.WOOD.rating(),
            RotorSpec.WOOD.windDiameter(),
            RotorSpec.WOOD.waterDiameter(),
            8,
            RotorSpec.WOOD.maxDurability(),
            RotorSpec.WOOD.maxSafeWind(),
            RotorSpec.WOOD.waterAllowed(),
            "mhera:textures/items/rotor/wood_rotor_model.png"
    );

    public static final EceraRotorDefinition BRONZE = new EceraRotorDefinition(
            EceraIds.MHERA_BRONZE_ROTOR,
            EceraIds.MHERA_BRONZE_ROTOR,
            RotorSpec.BRONZE.rating(),
            RotorSpec.BRONZE.windDiameter(),
            RotorSpec.BRONZE.waterDiameter(),
            10,
            RotorSpec.BRONZE.maxDurability(),
            RotorSpec.BRONZE.maxSafeWind(),
            RotorSpec.BRONZE.waterAllowed(),
            "mhera:textures/items/rotor/bronze_rotor_model.png"
    );

    public static final EceraRotorDefinition IRON = new EceraRotorDefinition(
            EceraIds.MHERA_IRON_ROTOR,
            EceraIds.MHERA_IRON_ROTOR,
            RotorSpec.IRON.rating(),
            RotorSpec.IRON.windDiameter(),
            RotorSpec.IRON.waterDiameter(),
            10,
            RotorSpec.IRON.maxDurability(),
            RotorSpec.IRON.maxSafeWind(),
            RotorSpec.IRON.waterAllowed(),
            "mhera:textures/items/rotor/iron_rotor_model.png"
    );

    public static final EceraRotorDefinition STEEL = new EceraRotorDefinition(
            EceraIds.MHERA_STEEL_ROTOR,
            EceraIds.MHERA_STEEL_ROTOR,
            RotorSpec.STEEL.rating(),
            RotorSpec.STEEL.windDiameter(),
            RotorSpec.STEEL.waterDiameter(),
            11,
            RotorSpec.STEEL.maxDurability(),
            RotorSpec.STEEL.maxSafeWind(),
            RotorSpec.STEEL.waterAllowed(),
            "mhera:textures/items/rotor/steel_rotor_model.png"
    );

    public static final EceraRotorDefinition CARBON = new EceraRotorDefinition(
            EceraIds.MHERA_CARBON_ROTOR,
            EceraIds.MHERA_CARBON_ROTOR,
            RotorSpec.CARBON.rating(),
            RotorSpec.CARBON.windDiameter(),
            RotorSpec.CARBON.waterDiameter(),
            12,
            RotorSpec.CARBON.maxDurability(),
            RotorSpec.CARBON.maxSafeWind(),
            RotorSpec.CARBON.waterAllowed(),
            "mhera:textures/items/rotor/carbon_rotor_model.png"
    );

    public static final EceraRotorDefinition IRIDIUM = new EceraRotorDefinition(
            EceraIds.IRIDIUM_ROTOR_ID,
            EceraIds.IRIDIUM_ROTOR_ID,
            EceraConfigDefaults.IRIDIUM_ROTOR_RATING,
            EceraConfigDefaults.IRIDIUM_ROTOR_WIND_DIAMETER,
            EceraConfigDefaults.IRIDIUM_ROTOR_WATER_DIAMETER,
            EceraConfigDefaults.IRIDIUM_ROTOR_BLADE_WIDTH,
            EceraConfigDefaults.IRIDIUM_ROTOR_MAX_DURABILITY,
            EceraConfigDefaults.IRIDIUM_ROTOR_MAX_SAFE_WIND,
            true,
            "ecera:textures/item/iridium_rotor_model.png"
    );

    /** Shared default rotor registry pre-loaded with the 5 Machinera rotors + Ecolera Iridium Rotor. */
    public static final EceraRotorRegistry DEFAULT = new EceraRotorRegistry();

    private final Map<String, EceraRotorDefinition> byId = new LinkedHashMap<>();
    private final Map<String, EceraRotorDefinition> byItemId = new LinkedHashMap<>();
    private final List<Function<String, Optional<EceraRotorDefinition>>> externalResolvers =
            new CopyOnWriteArrayList<>();
    private final List<Consumer<EceraRotorDefinition>> registrationListeners =
            new CopyOnWriteArrayList<>();

    private volatile List<EceraRotorDefinition> snapshot = List.of();
    private volatile Map<String, EceraRotorDefinition> idView = Map.of();
    private volatile Map<String, EceraRotorDefinition> itemView = Map.of();

    public EceraRotorRegistry() {
        registerInternal(WOOD);
        registerInternal(BRONZE);
        registerInternal(IRON);
        registerInternal(STEEL);
        registerInternal(CARBON);
        registerInternal(IRIDIUM);
        rebuildLocked();
    }

    /** Registers or updates a rotor definition in this registry. */
    public EceraRotorDefinition register(EceraRotorDefinition definition) {
        Objects.requireNonNull(definition, "definition");
        synchronized (this) {
            registerInternal(definition);
            rebuildLocked();
        }
        for (var listener : registrationListeners) {
            listener.accept(definition);
        }
        return definition;
    }

    /**
     * Registers a listener notified immediately for all existing entries and whenever a new rotor
     * definition is registered (used to mirror addon rotors into Machinera's shared rotor bus).
     */
    public void addRegistrationListener(Consumer<EceraRotorDefinition> listener) {
        Objects.requireNonNull(listener, "listener");
        registrationListeners.add(listener);
        for (EceraRotorDefinition existing : snapshot) {
            listener.accept(existing);
        }
    }

    /** Removes a previously registered listener (primarily for testing). */
    public boolean removeRegistrationListener(Consumer<EceraRotorDefinition> listener) {
        return registrationListeners.remove(listener);
    }

    /**
     * Registers a fallback resolver queried by item/definition ID when no local entry is present.
     * Reserved as the Phase 3A bridge hook for Machinera's shared rotor registry.
     */
    public void registerExternalResolver(Function<String, Optional<EceraRotorDefinition>> resolver) {
        Objects.requireNonNull(resolver, "resolver");
        externalResolvers.add(resolver);
    }

    /** Removes a previously registered fallback resolver (primarily for testing). */
    public boolean unregisterExternalResolver(Function<String, Optional<EceraRotorDefinition>> resolver) {
        return externalResolvers.remove(resolver);
    }

    /** Looks up a rotor definition by its unique ID. */
    public Optional<EceraRotorDefinition> byId(String id) {
        if (id == null || id.isEmpty()) {
            return Optional.empty();
        }
        EceraRotorDefinition local = idView.get(id);
        if (local != null) {
            return Optional.of(local);
        }
        return queryExternal(id);
    }

    /** Looks up a rotor definition by full namespaced item registry ID. */
    public Optional<EceraRotorDefinition> byItemId(String itemId) {
        if (itemId == null || itemId.isEmpty()) {
            return Optional.empty();
        }
        EceraRotorDefinition local = itemView.get(itemId);
        if (local != null) {
            return Optional.of(local);
        }
        return queryExternal(itemId);
    }

    /** Returns {@code true} if {@code itemId} corresponds to a registered or externally bridged rotor. */
    public boolean isRotorItem(String itemId) {
        return byItemId(itemId).isPresent();
    }

    /** Returns the registered definition corresponding to a legacy {@link RotorSpec}. */
    public EceraRotorDefinition forLegacySpec(RotorSpec spec) {
        Objects.requireNonNull(spec, "spec");
        return byItemId(spec.itemId()).orElseGet(() -> switch (spec) {
            case WOOD -> WOOD;
            case BRONZE -> BRONZE;
            case IRON -> IRON;
            case STEEL -> STEEL;
            case CARBON -> CARBON;
        });
    }

    /** Returns an unmodifiable snapshot of all explicitly registered rotor definitions. */
    public List<EceraRotorDefinition> all() {
        return snapshot;
    }

    private Optional<EceraRotorDefinition> queryExternal(String key) {
        for (var resolver : externalResolvers) {
            Optional<EceraRotorDefinition> found = resolver.apply(key);
            if (found != null && found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    private void registerInternal(EceraRotorDefinition def) {
        byId.put(def.id(), def);
        byItemId.put(def.itemId(), def);
    }

    private void rebuildLocked() {
        this.snapshot = Collections.unmodifiableList(new ArrayList<>(byId.values()));
        this.idView = Collections.unmodifiableMap(new LinkedHashMap<>(byId));
        this.itemView = Collections.unmodifiableMap(new LinkedHashMap<>(byItemId));
    }
}
