package com.ecolera.ecera.common.kinetic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Thread-safe open registry of {@link KineticTierSpec} definitions, pre-populated with
 * {@link KineticMachineTier#values()}.
 */
public final class KineticTierRegistry {

    /** Shared default registry pre-loaded with STANDARD, DURABLE, OVERCLOCKED, PRECISION. */
    public static final KineticTierRegistry DEFAULT = new KineticTierRegistry();

    private final Map<String, KineticTierSpec> byId = new LinkedHashMap<>();
    private volatile List<KineticTierSpec> snapshot = List.of();
    private volatile Map<String, KineticTierSpec> idView = Map.of();

    public KineticTierRegistry() {
        for (KineticMachineTier tier : KineticMachineTier.values()) {
            byId.put(tier.id(), tier);
        }
        rebuildLocked();
    }

    /** Registers or updates a kinetic generator tier specification. */
    public synchronized KineticTierSpec register(KineticTierSpec spec) {
        Objects.requireNonNull(spec, "spec");
        byId.put(spec.id(), spec);
        rebuildLocked();
        return spec;
    }

    /** Looks up a kinetic tier by ID. */
    public Optional<KineticTierSpec> byId(String id) {
        if (id == null || id.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(idView.get(id));
    }

    /** Returns the 0-based index of {@code spec} in {@link #all()}, or {@code -1} if absent. */
    public int indexOf(KineticTierSpec spec) {
        if (spec == null) {
            return -1;
        }
        List<KineticTierSpec> current = snapshot;
        for (int i = 0; i < current.size(); i++) {
            if (spec.id().equals(current.get(i).id())) {
                return i;
            }
        }
        return -1;
    }

    /** Returns the tier at {@code index}, falling back to {@link KineticMachineTier#DURABLE}. */
    public KineticTierSpec byIndex(int index) {
        List<KineticTierSpec> current = snapshot;
        return index >= 0 && index < current.size() ? current.get(index) : KineticMachineTier.DURABLE;
    }

    /** Returns an unmodifiable snapshot of all registered kinetic tiers in registration order. */
    public List<KineticTierSpec> all() {
        return snapshot;
    }

    private void rebuildLocked() {
        this.snapshot = Collections.unmodifiableList(new ArrayList<>(byId.values()));
        this.idView = Collections.unmodifiableMap(new LinkedHashMap<>(byId));
    }
}
