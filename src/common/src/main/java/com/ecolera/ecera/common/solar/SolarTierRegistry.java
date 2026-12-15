package com.ecolera.ecera.common.solar;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Thread-safe open registry of {@link SolarTierSpec} definitions, pre-populated with
 * {@link SolarTier#values()}.
 */
public final class SolarTierRegistry {

    /** Shared default registry pre-loaded with ADVANCED, HYBRID, ULTIMATE_HYBRID, QUANTUM. */
    public static final SolarTierRegistry DEFAULT = new SolarTierRegistry();

    private final Map<String, SolarTierSpec> byId = new LinkedHashMap<>();
    private final Map<String, SolarTierSpec> byBlockPath = new LinkedHashMap<>();
    private record Snapshot(List<SolarTierSpec> all, Map<String, SolarTierSpec> ids,
                            Map<String, SolarTierSpec> paths) {}

    private volatile Snapshot snapshot;

    public SolarTierRegistry() {
        for (SolarTier tier : SolarTier.values()) {
            byId.put(tier.id(), tier);
            byBlockPath.put(tier.blockPath(), tier);
        }
        rebuildLocked();
    }

    /** Registers or updates a solar panel tier specification. */
    public synchronized SolarTierSpec register(SolarTierSpec spec) {
        Objects.requireNonNull(spec, "spec");
        var owner = byBlockPath.get(spec.blockPath());
        if (owner != null && !owner.id().equals(spec.id())) {
            throw new IllegalArgumentException("Path " + spec.blockPath() + " already belongs to " + owner.id());
        }
        var previous = byId.put(spec.id(), spec);
        if (previous != null) byBlockPath.remove(previous.blockPath(), previous);
        byBlockPath.put(spec.blockPath(), spec);
        rebuildLocked();
        return spec;
    }

    /** Looks up a solar tier by unique ID. */
    public Optional<SolarTierSpec> byId(String id) {
        if (id == null || id.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(snapshot.ids().get(id));
    }

    /** Looks up a solar tier by block registry path. */
    public Optional<SolarTierSpec> byBlockPath(String blockPath) {
        if (blockPath == null || blockPath.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(snapshot.paths().get(blockPath));
    }

    /** Returns an unmodifiable snapshot of all registered solar tiers in registration order. */
    public List<SolarTierSpec> all() {
        return snapshot.all();
    }

    private void rebuildLocked() {
        snapshot = new Snapshot(List.copyOf(byId.values()), Map.copyOf(byId), Map.copyOf(byBlockPath));
    }
}
