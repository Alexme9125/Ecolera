package com.ecolera.ecera.common.solar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Thread-safe programmatic recipe registry for the Molecular Transformer.
 *
 * <p>Recipes registered via {@link #registerAddon(MolecularTransformerRecipeDefinition)} survive
 * datapack reloads automatically and are merged alongside JSON recipes on both Forge 1.19.2 and
 * NeoForge 1.21.1 / 26.x (including JEI and EMI recipe views).
 */
public final class MolecularTransformerRegistry {

    /** Shared default registry for addon-registered Molecular Transformer recipes. */
    public static final MolecularTransformerRegistry DEFAULT = new MolecularTransformerRegistry();

    private final Map<String, MolecularTransformerRecipeDefinition> addons = new LinkedHashMap<>();
    private volatile List<MolecularTransformerRecipeDefinition> snapshot = List.of();
    private volatile Map<String, MolecularTransformerRecipeDefinition> idView = Map.of();

    /** Registers or updates a programmatic Molecular Transformer recipe that survives reloads. */
    public synchronized MolecularTransformerRecipeDefinition registerAddon(
            MolecularTransformerRecipeDefinition recipe) {
        Objects.requireNonNull(recipe, "recipe");
        addons.put(recipe.id(), recipe);
        rebuildLocked();
        return recipe;
    }

    /** Removes a previously registered addon recipe by ID (primarily for testing). */
    public synchronized boolean unregisterAddon(String id) {
        if (id == null) {
            return false;
        }
        boolean removed = addons.remove(id) != null;
        if (removed) {
            rebuildLocked();
        }
        return removed;
    }

    /** Clears all programmatic addon recipes (primarily for testing). */
    public synchronized void clearAddons() {
        addons.clear();
        rebuildLocked();
    }

    /** Looks up a programmatic addon recipe by ID. */
    public Optional<MolecularTransformerRecipeDefinition> byId(String id) {
        if (id == null || id.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(idView.get(id));
    }

    /** Returns an unmodifiable snapshot of all programmatic addon recipes. */
    public List<MolecularTransformerRecipeDefinition> addonRecipes() {
        return snapshot;
    }

    private void rebuildLocked() {
        this.snapshot = Collections.unmodifiableList(new ArrayList<>(addons.values()));
        this.idView = Collections.unmodifiableMap(new LinkedHashMap<>(addons));
    }
}
