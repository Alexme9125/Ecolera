package com.ecolera.ecera.common.giant;

import com.ecolera.ecera.common.config.EceraIds;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Extensible registry of {@link GiantMachineSpec} definitions and optional
 * {@link GiantStructureValidator} rules.
 *
 * <p>Pre-populated with all five built-in {@link GiantMachineKind} types and open to addon mods via
 * {@link #register(GiantMachineSpec)} or {@link #register(GiantMachineSpec, GiantStructureValidator)}.
 */
public final class GiantMachineRegistry {

    /** Shared default registry pre-loaded with Ecolera's built-in giant machines. */
    public static final GiantMachineRegistry DEFAULT = new GiantMachineRegistry();

    private final Map<String, GiantMachineSpec> byId = new LinkedHashMap<>();
    private final Map<String, GiantMachineSpec> byUnitBlockPath = new LinkedHashMap<>();
    private final Map<String, GiantStructureValidator> validators = new LinkedHashMap<>();
    private final Set<String> builtInIds = new LinkedHashSet<>();

    /**
     * Creates a new registry pre-populated with the five built-in {@link GiantMachineKind} specs.
     */
    public GiantMachineRegistry() {
        for (GiantMachineKind kind : GiantMachineKind.values()) {
            GiantMachineSpec spec = kind.spec();
            register(spec, GiantStructureValidator.homogeneous(EceraIds.MOD_ID + ":" + spec.unitBlockPath()));
            builtInIds.add(spec.id());
        }
    }

    /**
     * Registers a new giant machine specification using the default homogeneous 27-block validator.
     *
     * @param spec machine specification to register
     * @return the registered {@code spec}
     * @throws IllegalArgumentException if a spec with the same {@code id} or {@code unitBlockPath} already exists
     */
    public synchronized GiantMachineSpec register(GiantMachineSpec spec) {
        Objects.requireNonNull(spec, "spec");
        String defaultBlockId =
                spec.unitBlockPath().contains(":")
                        ? spec.unitBlockPath()
                        : EceraIds.MOD_ID + ":" + spec.unitBlockPath();
        return register(spec, GiantStructureValidator.homogeneous(defaultBlockId));
    }

    /**
     * Registers a new giant machine specification together with an optional custom
     * {@link GiantStructureValidator} (allowing heterogeneous 3x3x3 multiblocks).
     */
    public synchronized GiantMachineSpec register(
            GiantMachineSpec spec, GiantStructureValidator validator) {
        Objects.requireNonNull(spec, "spec");
        if (byId.containsKey(spec.id())) {
            throw new IllegalArgumentException("Duplicate GiantMachineSpec id: " + spec.id());
        }
        if (byUnitBlockPath.containsKey(spec.unitBlockPath())) {
            throw new IllegalArgumentException("Duplicate GiantMachineSpec unitBlockPath: " + spec.unitBlockPath());
        }
        byId.put(spec.id(), spec);
        byUnitBlockPath.put(spec.unitBlockPath(), spec);
        if (validator != null) {
            validators.put(spec.id(), validator);
        }
        return spec;
    }

    /** Returns {@code true} if {@code id} belongs to one of Ecolera's 5 built-in giant machine types. */
    public synchronized boolean isBuiltIn(String id) {
        return id != null && builtInIds.contains(id);
    }

    /** Returns the registered {@link GiantStructureValidator} for {@code id}, if present. */
    public synchronized Optional<GiantStructureValidator> validatorFor(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(validators.get(id));
    }

    /** Looks up a spec by its unique ID (e.g. {@code "ore_washer"}). */
    public synchronized Optional<GiantMachineSpec> byId(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(byId.get(id));
    }

    /** Looks up a spec by its unit block registry path (e.g. {@code "giant_ore_washer_unit"}). */
    public synchronized Optional<GiantMachineSpec> byUnitBlockPath(String unitBlockPath) {
        if (unitBlockPath == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(byUnitBlockPath.get(unitBlockPath));
    }

    /** Returns an unmodifiable snapshot of all registered giant machine specs in registration order. */
    public synchronized Collection<GiantMachineSpec> all() {
        return Collections.unmodifiableList(new java.util.ArrayList<>(byId.values()));
    }

    /** Returns the total number of registered giant machine specs. */
    public synchronized int size() {
        return byId.size();
    }
}
