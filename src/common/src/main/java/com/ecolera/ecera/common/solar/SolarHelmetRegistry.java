package com.ecolera.ecera.common.solar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Thread-safe open registry of {@link SolarHelmetDefinition} entries, pre-populated with
 * {@link SolarHelmetSpec#values()}.
 */
public final class SolarHelmetRegistry {

    /** Shared default registry pre-loaded with ADVANCED, HYBRID, ULTIMATE_HYBRID. */
    public static final SolarHelmetRegistry DEFAULT = new SolarHelmetRegistry();

    private final Map<String, SolarHelmetDefinition> byId = new LinkedHashMap<>();
    private final Map<String, SolarHelmetDefinition> byItemPath = new LinkedHashMap<>();
    private volatile List<SolarHelmetDefinition> snapshot = List.of();
    private volatile Map<String, SolarHelmetDefinition> idView = Map.of();
    private volatile Map<String, SolarHelmetDefinition> pathView = Map.of();

    public SolarHelmetRegistry() {
        for (SolarHelmetSpec spec : SolarHelmetSpec.values()) {
            byId.put(spec.id(), spec);
            byItemPath.put(spec.itemPath(), spec);
        }
        rebuildLocked();
    }

    /** Registers or updates a solar helmet definition. */
    public synchronized SolarHelmetDefinition register(SolarHelmetDefinition definition) {
        Objects.requireNonNull(definition, "definition");
        byId.put(definition.id(), definition);
        byItemPath.put(definition.itemPath(), definition);
        rebuildLocked();
        return definition;
    }

    /** Looks up a helmet definition by unique ID. */
    public Optional<SolarHelmetDefinition> byId(String id) {
        if (id == null || id.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(idView.get(id));
    }

    /** Looks up a helmet definition by item registry path. */
    public Optional<SolarHelmetDefinition> byItemPath(String itemPath) {
        if (itemPath == null || itemPath.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(pathView.get(itemPath));
    }

    /** Returns an unmodifiable snapshot of all registered solar helmet definitions. */
    public List<SolarHelmetDefinition> all() {
        return snapshot;
    }

    private void rebuildLocked() {
        this.snapshot = Collections.unmodifiableList(new ArrayList<>(byId.values()));
        this.idView = Collections.unmodifiableMap(new LinkedHashMap<>(byId));
        this.pathView = Collections.unmodifiableMap(new LinkedHashMap<>(byItemPath));
    }
}
