package com.ecolera.ecera.common.solar;

import com.ecolera.ecera.common.config.EceraConfigDefaults;

/** Creative supply with one output budget across all ports, controlled by a redstone signal. */
public final class QuantumGeneratorEngine {
    public static final int MAX_PRODUCTION = 8_388_608;
    private static final int[] PRESETS = {128, 512, 2_048, 8_192, 32_768, MAX_PRODUCTION};

    // Normal click production buttons (0..5)
    public static final int EVENT_SUB_100 = 0;
    public static final int EVENT_SUB_10 = 1;
    public static final int EVENT_SUB_1 = 2;
    public static final int EVENT_ADD_1 = 3;
    public static final int EVENT_ADD_10 = 4;
    public static final int EVENT_ADD_100 = 5;

    // Shift-click production buttons (10..15)
    public static final int EVENT_SUB_500 = 10;
    public static final int EVENT_SUB_50 = 11;
    public static final int EVENT_SUB_5 = 12;
    public static final int EVENT_ADD_5 = 13;
    public static final int EVENT_ADD_50 = 14;
    public static final int EVENT_ADD_500 = 15;

    public static final int EVENT_PRESET_1 = 20;

    private int production;
    private boolean active = true;

    public QuantumGeneratorEngine() {
        this(EceraConfigDefaults.QUANTUM_GENERATOR_DEFAULT_PRODUCTION);
    }

    public QuantumGeneratorEngine(int production) {
        setProduction(production);
    }

    /** The selected rate is independent of redstone inhibition. */
    public int production() { return production; }

    public void setProduction(int value) {
        production = Math.max(0, Math.min(MAX_PRODUCTION, value));
    }

    public void adjustProduction(int delta) {
        production = (int) Math.max(0L, Math.min(MAX_PRODUCTION, (long) production + delta));
    }

    public boolean isActive() { return active; }
    public void updateRedstone(boolean powered) { active = !powered; }
    public void updateRedstoneSignal(int signal) { active = signal <= 0; }
    public int totalOfferedEnergy() { return active ? production : 0; }

    /** Returns the displayed FE/t preset for a zero-based button index. */
    public static int preset(int index) {
        if (index < 0 || index >= PRESETS.length) throw new IllegalArgumentException("Unknown preset");
        return PRESETS[index];
    }

    public static boolean isValidButtonEvent(int id) {
        return (id >= 0 && id < 6) || (id >= 10 && id < 16) || (id >= 20 && id < 26);
    }

    public boolean handleButtonEvent(int eventId) {
        if (!isValidButtonEvent(eventId)) return false;
        if (eventId >= 20) setProduction(preset(eventId-20));
        else {
            int change = switch (eventId % 10) {
                case 0 -> -100;
                case 1 -> -10;
                case 2 -> -1;
                case 3 -> 1;
                case 4 -> 10;
                default -> 100;
            };
            adjustProduction(eventId >= 10 ? change * 5 : change);
        }
        return true;
    }
}
