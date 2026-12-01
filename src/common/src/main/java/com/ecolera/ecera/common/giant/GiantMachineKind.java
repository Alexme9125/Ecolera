package com.ecolera.ecera.common.giant;

import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.config.EceraIds;

/**
 * Built-in Giant Machine kinds shipped in Ecolera.
 */
public enum GiantMachineKind {

    /** Giant Macerator: 300t / 2 EU/t per op, HV base tier. */
    MACERATOR(new GiantMachineSpec(
            "macerator",
            EceraIds.GIANT_MACERATOR_UNIT,
            EceraIds.MHERA_MACERATOR,
            300,
            2,
            EceraConfigDefaults.GIANT_BASE_TIER,
            0,
            0,
            0
    )),

    /** Giant Compressor: 300t / 2 EU/t per op, HV base tier. */
    COMPRESSOR(new GiantMachineSpec(
            "compressor",
            EceraIds.GIANT_COMPRESSOR_UNIT,
            EceraIds.MHERA_COMPRESSOR,
            300,
            2,
            EceraConfigDefaults.GIANT_BASE_TIER,
            0,
            0,
            0
    )),

    /** Giant Recycler: 45t / 1 EU/t per op, independent 1/8 scrap roll per op, HV base tier. */
    RECYCLER(new GiantMachineSpec(
            "recycler",
            EceraIds.GIANT_RECYCLER_UNIT,
            EceraIds.MHERA_RECYCLER,
            45,
            1,
            EceraConfigDefaults.GIANT_BASE_TIER,
            0,
            0,
            EceraConfigDefaults.GIANT_RECYCLER_SCRAP_DENOMINATOR
    )),

    /** Giant Extractor: 300t / 2 EU/t per op, HV base tier. */
    EXTRACTOR(new GiantMachineSpec(
            "extractor",
            EceraIds.GIANT_EXTRACTOR_UNIT,
            EceraIds.MHERA_EXTRACTOR,
            300,
            2,
            EceraConfigDefaults.GIANT_BASE_TIER,
            0,
            0,
            0
    )),

    /** Giant Ore Washing Plant: 500t / 16 EU/t + 1,000 mB water per op, 64,000 mB tank, HV base tier. */
    ORE_WASHER(new GiantMachineSpec(
            "ore_washer",
            EceraIds.GIANT_ORE_WASHER_UNIT,
            EceraIds.MHERA_ORE_WASHING_PLANT,
            500,
            16,
            EceraConfigDefaults.GIANT_BASE_TIER,
            EceraConfigDefaults.GIANT_ORE_WASHER_TANK_CAPACITY_MB,
            EceraConfigDefaults.GIANT_ORE_WASHER_WATER_PER_OP_MB,
            0
    ));

    private final GiantMachineSpec spec;

    GiantMachineKind(GiantMachineSpec spec) {
        this.spec = spec;
    }

    /** Returns the immutable {@link GiantMachineSpec} for this built-in kind. */
    public GiantMachineSpec spec() {
        return spec;
    }

    /** Returns the type ID (e.g. {@code "macerator"}). */
    public String id() {
        return spec.id();
    }

    /** Returns the canonical unit block registry path (e.g. {@code "giant_macerator_unit"}). */
    public String unitBlockPath() {
        return spec.unitBlockPath();
    }
}
