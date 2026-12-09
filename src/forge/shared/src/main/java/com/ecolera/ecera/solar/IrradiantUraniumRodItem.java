package com.ecolera.ecera.solar;

import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.machinera.mhera.industrial.PowerPlatform;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * High-flux irradiant uranium fuel rod ({@code ecera:irradiant_uranium_rod}) registered into
 * Machinera's {@code ReactorComponentRegistry}.
 *
 * <p>Reads wear directly from Machinera's public {@link PowerPlatform#reactorUse(ItemStack)} API to
 * display remaining fuel cycles across Forge 1.19.2 and 1.20.1.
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

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return false;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            @Nullable Level level,
            List<Component> tooltip,
            TooltipFlag flag) {
        int max = EceraConfigDefaults.IRRADIANT_URANIUM_ROD_MAX_CYCLES;
        int remaining = remainingCycles(stack);
        int soloEu = (int) Math.round(EceraConfigDefaults.IRRADIANT_URANIUM_ROD_EU_PER_PULSE);
        int soloHeat =
                (int) Math.round(EceraConfigDefaults.IRRADIANT_URANIUM_ROD_HEAT_MULTIPLIER * 2.0);
        tooltip.add(
                Component.translatable("tooltip.ecera.irradiant_uranium_rod.output", soloEu, soloHeat)
                        .withStyle(ChatFormatting.GOLD));
        tooltip.add(
                Component.translatable("tooltip.ecera.irradiant_uranium_rod.cycles", remaining, max)
                        .withStyle(ChatFormatting.AQUA));
        tooltip.add(
                Component.translatable("tooltip.ecera.irradiant_uranium_rod.hint")
                        .withStyle(ChatFormatting.GRAY));
    }
}
