package com.ecolera.ecera.common.storage;

/** Shared registration keys. Tank volumes are derived from the installed Machinera specs. */
public enum StorageKind {
    ITEMS("item_compression_frame", ""),
    HUB("energy_hub_component", ""),
    TANK("giant_tank", "tank"),
    BRONZE("giant_bronze_tank", "bronze_tank"),
    IRON("giant_iron_tank", "iron_tank"),
    STEEL("giant_steel_tank", "steel_tank"),
    IRIDIUM("giant_iridium_tank", "iridium_tank");

    public static final int TANK_MULTIPLIER = 30;
    public static final int FE_PER_TICK = 4;
    public static final int BUFFER_FE = 4000;
    public final String path;
    public final String source;

    StorageKind(String path, String source) {
        this.path = path;
        this.source = source;
    }

    public boolean tank() {
        return !source.isEmpty();
    }
}
