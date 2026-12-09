package com.ecolera.ecera.solar;

import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.machinera.mhera.industrial.PowerPlatform;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * High-flux irradiant uranium fuel rod ({@code ecera:irradiant_uranium_rod}) registered into
 * Machinera's {@code ReactorComponentRegistry}.
 *
 * <p>Reads wear directly from Machinera's public {@link PowerPlatform#reactorUse(ItemStack)} API to
 * display remaining fuel cycles across all NeoForge versions.
 */
public class IrradiantUraniumRodItem extends Item {

    public IrradiantUraniumRodItem(Properties properties) {
        super(properties);
    }

    public static int remainingCycles(ItemStack stack) {
        int max = EceraConfigDefaults.IRRADIANT_URANIUM_ROD_MAX_CYCLES;
        int used = Math.max(0, Math.min(max, PowerPlatform.reactorUse(stack)));
        return max - used;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return PowerPlatform.reactorUse(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int max = EceraConfigDefaults.IRRADIANT_URANIUM_ROD_MAX_CYCLES;
        return Math.round(13.0F * remainingCycles(stack) / (float) max);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        int max = EceraConfigDefaults.IRRADIANT_URANIUM_ROD_MAX_CYCLES;
        float fraction = Math.max(0.0F, Math.min(1.0F, remainingCycles(stack) / (float) max));
        return Mth.hsvToRgb(fraction / 3.0F, 1.0F, 1.0F);
    }
}
