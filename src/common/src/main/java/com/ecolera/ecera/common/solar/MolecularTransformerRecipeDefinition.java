package com.ecolera.ecera.common.solar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Platform-neutral Molecular Transformer recipe definition registered programmatically via
 * {@link MolecularTransformerRegistry#registerAddon(MolecularTransformerRecipeDefinition)}.
 *
 * <p>Supports single or multi-entry item/tag inputs (matching Forge 1.19.2 multi-entry
 * {@code Ingredient} semantics) as well as item or tag outputs.
 *
 * @param id               unique namespaced recipe ID (e.g. {@code "myaddon:mt_custom_alloy"})
 * @param inputItemsOrTags non-empty list of item IDs ({@code "ns:item"}) or item tags ({@code "#ns:tag"})
 * @param inputCount       consumed input stack count ({@code >= 1})
 * @param outputItemOrTag  output item ID ({@code "ns:item"}) or tag ({@code "#ns:tag"})
 * @param outputCount      produced output stack count ({@code >= 1})
 * @param energyEu         total EU required ({@code >= 1})
 * @param requiredMod      optional mod ID required for activation (empty = always active)
 */
public record MolecularTransformerRecipeDefinition(
        String id,
        List<String> inputItemsOrTags,
        int inputCount,
        String outputItemOrTag,
        int outputCount,
        long energyEu,
        String requiredMod
) {

    public MolecularTransformerRecipeDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(inputItemsOrTags, "inputItemsOrTags");
        Objects.requireNonNull(outputItemOrTag, "outputItemOrTag");
        if (id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        List<String> cleanedInputs = new ArrayList<>(inputItemsOrTags.size());
        for (String entry : inputItemsOrTags) {
            if (entry != null && !entry.isBlank()) {
                cleanedInputs.add(entry.trim());
            }
        }
        if (cleanedInputs.isEmpty()) {
            throw new IllegalArgumentException("inputItemsOrTags must contain at least one non-blank entry");
        }
        if (inputCount < 1) {
            throw new IllegalArgumentException("inputCount must be >= 1");
        }
        if (outputItemOrTag.isBlank()) {
            throw new IllegalArgumentException("outputItemOrTag must not be blank");
        }
        if (outputCount < 1) {
            throw new IllegalArgumentException("outputCount must be >= 1");
        }
        if (energyEu < 1L) {
            throw new IllegalArgumentException("energyEu must be >= 1");
        }
        id = id.trim();
        inputItemsOrTags = Collections.unmodifiableList(cleanedInputs);
        outputItemOrTag = outputItemOrTag.trim();
        requiredMod = requiredMod == null ? "" : requiredMod.trim();
    }

    /** Convenience factory for a single item-to-item Molecular Transformer recipe. */
    public static MolecularTransformerRecipeDefinition ofItem(
            String id,
            String inputItemId,
            int inputCount,
            String outputItemId,
            int outputCount,
            long energyEu) {
        return new MolecularTransformerRecipeDefinition(
                id, List.of(inputItemId), inputCount, outputItemId, outputCount, energyEu, "");
    }

    /** Convenience factory for a tag-input Molecular Transformer recipe. */
    public static MolecularTransformerRecipeDefinition ofTag(
            String id,
            String inputTagId,
            int inputCount,
            String outputItemOrTag,
            int outputCount,
            long energyEu) {
        String normalizedTag = inputTagId.startsWith("#") ? inputTagId : "#" + inputTagId;
        return new MolecularTransformerRecipeDefinition(
                id, List.of(normalizedTag), inputCount, outputItemOrTag, outputCount, energyEu, "");
    }

    /** Returns {@code true} if {@link #outputItemOrTag()} refers to a tag ({@code #ns:tag}). */
    public boolean isOutputTag() {
        return outputItemOrTag.startsWith("#");
    }

    /** Returns the output tag ID without leading {@code '#'}, or empty if not a tag. */
    public String outputTagId() {
        return isOutputTag() ? outputItemOrTag.substring(1).trim() : "";
    }

    /** Returns {@code true} if this recipe declares a {@link #requiredMod()}. */
    public boolean hasRequiredMod() {
        return !requiredMod.isEmpty();
    }
}
