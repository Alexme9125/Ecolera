package com.ecolera.ecera.common.solar;

import com.ecolera.ecera.common.config.EceraConfigDefaults;

import java.util.Objects;

/**
 * A Molecular Transformer accepts the unpaid part of one recipe. Both the paid balance and the
 * intake since the previous work tick survive a save independently.
 */
public final class MolecularTransformerEngine {

    /** Historical API identifier. Transfer limits are determined by the active recipe. */
    public static final int INPUT_TIER = EceraConfigDefaults.MOLECULAR_TRANSFORMER_INPUT_TIER;

    /** Maximum idle grace ticks before visual active state turns off. */
    public static final int MAX_IDLE_TICKS = EceraConfigDefaults.MOLECULAR_TRANSFORMER_MAX_IDLE_TICKS;


    /** Result of a single Molecular Transformer tick. */
    public enum TickResult {
        /** No valid recipe is present and no work was interrupted. */
        IDLE,
        /** An in-progress craft was aborted because the input or recipe disappeared. */
        CANCELLED,
        /** Actively accumulating FE toward the current recipe. */
        WORKING,
        /** Required FE reached, but paused because the output slot cannot accept the result yet. */
        OUTPUT_BLOCKED,
        /** Recipe finished cleanly; caller should consume input and insert output. */
        COMPLETED
    }

    private boolean working;
    private String activeRecipeKey;
    private long totalFe;
    private long energyUsed;
    private long energyIn;
    private long lastTickPower;
    private int idleTicks = MAX_IDLE_TICKS;
    private boolean outputBlocked;

    /**
     * Returns the exact remaining FE demanded for the active craft:
     * {@code max(0, totalFe - energyUsed - energyIn)}.
     *
     * @return demanded FE ({@code >= 0})
     */
    public long demanded() {
        if (!working || outputBlocked || totalFe <= 0L) {
            return 0L;
        }
        return Math.max(0L, totalFe - energyUsed - energyIn);
    }

    /** Accepts at most the outstanding balance and returns the actual amount delivered. */
    public long inject(long amount) {
        return receive(amount, false);
    }

    /**
     * Explicitly begins a craft for a recipe requiring {@code recipeTotalFe} FE.
     *
     * @param recipeKey     optional recipe identifier (may be {@code null})
     * @param recipeTotalFe required FE (must be strictly positive)
     * @throws IllegalArgumentException if {@code recipeTotalFe <= 0}
     */
    public void beginRecipe(String recipeKey, long recipeTotalFe) {
        if (recipeTotalFe <= 0L) {
            throw new IllegalArgumentException("recipeTotalFe must be positive: " + recipeTotalFe);
        }
        this.working = true;
        this.activeRecipeKey = recipeKey;
        this.totalFe = recipeTotalFe;
        this.energyUsed = 0L;
        this.energyIn = 0L;
        this.outputBlocked = false;
    }

    /**
     * Advances the Molecular Transformer by one tick without a recipe key.
     *
     * @param hasValidRecipe  whether a matching recipe exists for the input slot
     * @param recipeTotalFe   FE required by the recipe (values {@code <= 0} are rejected)
     * @param canAcceptOutput whether the output slot can currently receive the recipe output
     * @return {@link TickResult} describing what happened on this tick
     */
    public TickResult tick(boolean hasValidRecipe, long recipeTotalFe, boolean canAcceptOutput) {
        return tick(hasValidRecipe ? "" : null, recipeTotalFe, canAcceptOutput);
    }

    /**
     * Advances the Molecular Transformer by one tick.
     *
     * @param recipeKey       non-null recipe key if a valid recipe matches the input slot, or {@code null} if none
     * @param recipeTotalFe   FE required by the recipe (non-positive values are rejected)
     * @param canAcceptOutput whether the output slot can currently receive the recipe output
     * @return {@link TickResult} describing what happened on this tick
     */
    public TickResult tick(String recipeKey, long recipeTotalFe, boolean canAcceptOutput) {
        boolean validRecipe = recipeKey != null && recipeTotalFe > 0L;
        if (!validRecipe) {
            boolean wasWorking = working;
            resetWork();
            lastTickPower = 0L;
            incrementIdleTicks();
            return wasWorking ? TickResult.CANCELLED : TickResult.IDLE;
        }

        // If recipe changed mid-craft (different key or different FE requirement), restart cleanly.
        if (working && (!Objects.equals(activeRecipeKey, recipeKey) || totalFe != recipeTotalFe)) {
            resetWork();
        }

        if (!working) {
            if (!canAcceptOutput) {
                lastTickPower = 0L;
                outputBlocked = true;
                incrementIdleTicks();
                return TickResult.OUTPUT_BLOCKED;
            }
            beginRecipe(recipeKey, recipeTotalFe);
        }

        long consumed = energyIn;
        lastTickPower = consumed;
        energyIn = 0L;

        if (consumed > 0L) {
            energyUsed = Math.min(totalFe, energyUsed + consumed);
            idleTicks = 0;
        } else {
            incrementIdleTicks();
        }

        if (!canAcceptOutput) {
            outputBlocked = true;
            return TickResult.OUTPUT_BLOCKED;
        }
        if (energyUsed >= totalFe) {
            // Complete cleanly: clear energyIn and reset state for next craft.
            resetWork();
            idleTicks = 0;
            return TickResult.COMPLETED;
        }

        outputBlocked = false;
        return TickResult.WORKING;
    }

    /** Returns {@code true} if a craft is currently active (including paused on full output). */
    public boolean isWorking() {
        return working;
    }

    /** Returns {@code true} if completion or start is currently paused because output cannot fit. */
    public boolean isOutputBlocked() {
        return outputBlocked;
    }

    /**
     * Returns {@code true} if the transformer should render its active plasma core and emit light.
     * Guaranteed never to wrap or flicker after prolonged idle time.
     */
    public boolean isActive() {
        return idleTicks < MAX_IDLE_TICKS;
    }

    /** Returns the recipe key of the active craft, or {@code null} when idle. */
    public String activeRecipeKey() {
        return activeRecipeKey;
    }

    /** Returns the required FE of the active craft, or {@code 0L} when idle. */
    public long totalFe() {
        return totalFe;
    }

    /** Returns cumulative FE consumed toward the active craft. */
    public long energyUsed() {
        return energyUsed;
    }

    /** Returns FE buffered since the last tick awaiting consumption. */
    public long energyIn() {
        return energyIn;
    }

    /** Returns FE consumed during the most recent tick (for GUI FE/t readout). */
    public long lastTickPower() {
        return lastTickPower;
    }

    /** Returns the current idle tick counter, always in {@code [0, MAX_IDLE_TICKS]}. */
    public int idleTicks() {
        return idleTicks;
    }

    /** Returns normalized craft progress in {@code [0.0, 1.0]}. */
    public double progress() {
        if (!working || totalFe <= 0L) {
            return 0L;
        }
        return Math.max(0L, Math.min(1.0, (double) energyUsed / totalFe));
    }

    /** Returns integer progress percentage in {@code [0, 100]}. */
    public int progressPercent() {
        return (int) Math.floor(progress() * 100L);
    }

    /**
     * Scales craft progress to a GUI bar length.
     *
     * @param barLength bar pixel length
     * @return scaled pixel count in {@code [0, barLength]}
     */
    public int scaledProgress(int barLength) {
        if (barLength <= 0) {
            return 0;
        }
        return (int) Math.min(barLength, Math.floor(progress() * barLength));
    }

    /**
     * Restores persisted engine state from NBT/serialization with strict bounds validation.
     *
     * @param working         whether a craft was in progress
     * @param activeRecipeKey active recipe key
     * @param totalFe         required FE for the active craft
     * @param energyUsed      FE already consumed
     * @param energyIn        buffered FE awaiting tick consumption
     * @param idleTicks       idle counter
     * @param outputBlocked   whether output space must be rechecked before accepting FE
     */
    public void restoreState(
            boolean working,
            String activeRecipeKey,
            long totalFe,
            long energyUsed,
            long energyIn,
            int idleTicks,
            boolean outputBlocked
    ) {
        this.idleTicks = Math.max(0, Math.min(MAX_IDLE_TICKS, idleTicks));
        this.lastTickPower = 0L;
        this.outputBlocked = false;
        if (working && totalFe > 0L) {
            this.working = true;
            this.activeRecipeKey = activeRecipeKey;
            this.totalFe = totalFe;
            this.energyUsed = sanitizeNonNegative(energyUsed, totalFe);
            this.energyIn = sanitizeNonNegative(energyIn, totalFe - this.energyUsed);
            this.outputBlocked = outputBlocked;
        } else {
            resetWork();
        }
    }

    /** Splits the four synchronized FE values into little-endian, signed-slot-safe words. */
    public int energyWord(int index) {
        long value = switch (index >>> 2) {
            case 0 -> totalFe;
            case 1 -> energyUsed;
            case 2 -> lastTickPower;
            case 3 -> energyIn;
            default -> throw new IndexOutOfBoundsException(index);
        };
        return (int) (value >>> (16 * (index & 3))) & 0xffff;
    }

    /** Reassembles one FE value using unsigned words even if a platform sign-extended them. */
    public static long readEnergy(java.util.function.IntUnaryOperator word, int offset) {
        long value = 0;
        for (int i = 0; i < 4; i++) {
            value |= (word.applyAsInt(offset + i) & 0xffffL) << (16 * i);
        }
        return value;
    }

    private void resetWork() {
        this.working = false;
        this.activeRecipeKey = null;
        this.totalFe = 0L;
        this.energyUsed = 0L;
        this.energyIn = 0L;
        this.outputBlocked = false;
    }

    private void incrementIdleTicks() {
        if (idleTicks < MAX_IDLE_TICKS) {
            idleTicks++;
        }
    }

    private static long sanitizeNonNegative(long value, long max) {
        if (value <= 0L) {
            return 0L;
        }
        return Math.min(value, max);
    }

    /** Returns the accepted FE. A dry run changes neither outstanding work nor paid input. */
    public long receive(long amount, boolean simulate) {
        long accepted = Math.min(Math.max(0, amount), demanded());
        if (!simulate && accepted > 0) energyIn += accepted;
        return accepted;
    }
}
