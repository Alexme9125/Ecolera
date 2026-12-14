package com.ecolera.ecera.common.solar;

/**
 * Pure-Java callback representing an electric item or charging slot that can receive FE.
 */
@FunctionalInterface
public interface ChargeSink {

    /**
     * Attempts to transfer up to {@code availableFe} into this sink at the source's power {@code tier}.
     *
     * @param availableFe maximum FE offered (always {@code >= 0})
     * @param tier        charging source IC2 tier
     * @return actual FE accepted (clamped by callers to {@code [0, availableFe]})
     */
    double charge(double availableFe, int tier);
}
