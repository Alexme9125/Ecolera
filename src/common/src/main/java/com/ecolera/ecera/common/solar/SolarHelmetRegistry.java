package com.ecolera.ecera.common.solar;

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
    private record Snapshot(List<SolarHelmetDefinition> all, Map<String, SolarHelmetDefinition> ids,
                            Map<String, SolarHelmetDefinition> paths) {}

    private volatile Snapshot snapshot;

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
        var owner = byItemPath.get(definition.itemPath());
        if (owner != null && !owner.id().equals(definition.id())) {
            throw new IllegalArgumentException("Path " + definition.itemPath() + " already belongs to " + owner.id());
        }
        var previous = byId.put(definition.id(), definition);
        if (previous != null) byItemPath.remove(previous.itemPath(), previous);
        byItemPath.put(definition.itemPath(), definition);
        rebuildLocked();
        return definition;
    }

    /** Looks up a helmet definition by unique ID. */
    public Optional<SolarHelmetDefinition> byId(String id) {
        if (id == null || id.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(snapshot.ids().get(id));
    }

    /** Looks up a helmet definition by item registry path. */
    public Optional<SolarHelmetDefinition> byItemPath(String itemPath) {
        if (itemPath == null || itemPath.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(snapshot.paths().get(itemPath));
    }

    /** Returns an unmodifiable snapshot of all registered solar helmet definitions. */
    public List<SolarHelmetDefinition> all() {
        return snapshot.all();
    }

    private void rebuildLocked() {
        snapshot = new Snapshot(List.copyOf(byId.values()), Map.copyOf(byId), Map.copyOf(byItemPath));
    }
}
