package com.ecolera.ecera.solar;

import com.ecolera.ecera.api.EceraSolarHelmet;
import com.ecolera.ecera.bridge.EceraArmorSuitBridge;
import com.ecolera.ecera.common.solar.SolarHelmetDefinition;
import com.ecolera.ecera.common.solar.SolarHelmetSpec;
import com.ecolera.ecera.config.EceraConfig;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Shared pure logic for Ecolera and addon Solar Helmets across NeoForge 1.21.1 and 26.x.
 */
public final class SolarHelmetLogic {

    /** Cyan EU charge bar color matching Machinera powered gear. */
    public static final int BAR_COLOR = 0x58C7D5;

    private SolarHelmetLogic() {}

    public static double stored(ItemStack stack, SolarHelmetDefinition def) {
        if (stack == null || stack.isEmpty() || def == null) {
            return 0.0;
        }
        double raw = stack.getOrDefault(SolarKineticModule.HELMET_EU.get(), 0.0);
        if (!Double.isFinite(raw) || raw <= 0.0) {
            return 0.0;
        }
        return Math.min(def.capacity(), raw);
    }

    public static void setStored(ItemStack stack, SolarHelmetDefinition def, double eu) {
        if (stack == null || stack.isEmpty() || def == null) {
            return;
        }
        double clamped =
                Double.isFinite(eu) ? Math.max(0.0, Math.min(def.capacity(), eu)) : 0.0;
        if (clamped <= 0.0) {
            stack.remove(SolarKineticModule.HELMET_EU.get());
        } else {
            stack.set(SolarKineticModule.HELMET_EU.get(), clamped);
        }
    }

    public static double charge(
            ItemStack stack,
            SolarHelmetDefinition def,
            double offer,
            int chargerTier,
            boolean ignoreLimit,
            boolean simulate) {
        if (stack == null
                || stack.isEmpty()
                || def == null
                || stack.getCount() != 1
                || !Double.isFinite(offer)
                || offer <= 0.0
                || chargerTier < def.tier()) {
            return 0.0;
        }
        double prior = stored(stack, def);
        double room = Math.max(0.0, def.capacity() - prior);
        if (room <= 0.0) {
            return 0.0;
        }
        double limit = ignoreLimit ? offer : Math.min(offer, def.transferLimit());
        double accepted = Math.min(room, limit);
        if (!simulate && accepted > 0.0) {
            setStored(stack, def, prior + accepted);
        }
        return accepted;
    }

    public static int barWidth(ItemStack stack, SolarHelmetDefinition def) {
        if (def == null) {
            return 0;
        }
        double cap = def.capacity();
        if (cap <= 0.0) {
            return 0;
        }
        return (int) Math.round(13.0 * stored(stack, def) / cap);
    }

    public static EceraArmorSuitBridge.SuitClass suitClass(SolarHelmetDefinition def) {
        return def != null && def.hasQuantumAbilities()
                ? EceraArmorSuitBridge.SuitClass.QUANTUM
                : EceraArmorSuitBridge.SuitClass.NANO;
    }

    public static int configuredDayPower(SolarHelmetDefinition def) {
        if (def == null) {
            return 0;
        }
        SolarHelmetSpec legacy = def.legacySpec();
        if (legacy == SolarHelmetSpec.ADVANCED) {
            return EceraConfig.advancedHelmetGenDay();
        }
        if (legacy == SolarHelmetSpec.HYBRID) {
            return EceraConfig.hybridHelmetGenDay();
        }
        if (legacy == SolarHelmetSpec.ULTIMATE_HYBRID) {
            return EceraConfig.ultimateHelmetGenDay();
        }
        return def.defaultDayPower();
    }

    public static int configuredNightPower(SolarHelmetDefinition def) {
        if (def == null) {
            return 0;
        }
        SolarHelmetSpec legacy = def.legacySpec();
        if (legacy == SolarHelmetSpec.ADVANCED) {
            return EceraConfig.advancedHelmetGenNight();
        }
        if (legacy == SolarHelmetSpec.HYBRID) {
            return EceraConfig.hybridHelmetGenNight();
        }
        if (legacy == SolarHelmetSpec.ULTIMATE_HYBRID) {
            return EceraConfig.ultimateHelmetGenNight();
        }
        return def.defaultNightPower();
    }

    /** Creates a fully charged variant of the given helmet item for the Creative Mode Tab. */
    public static ItemStack createChargedStack(Item item) {
        ItemStack full = new ItemStack(item);
        if (item instanceof EceraSolarHelmet helmet) {
            helmet.eceraSetStored(full, helmet.eceraCapacity(full));
        }
        return full;
    }
}
