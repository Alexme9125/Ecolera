package com.ecolera.ecera.kinetic;

import com.ecolera.ecera.common.config.EceraConfigDefaults;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Late-game high-efficiency kinetic rotor ({@code ecera:iridium_rotor}) usable in both wind and
 * water kinetic generators across Ecolera and Machinera.
 */
public class IridiumRotorItem extends Item {

    public IridiumRotorItem(Properties properties) {
        super(properties);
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
        int max =
                stack.getMaxDamage() > 0
                        ? stack.getMaxDamage()
                        : EceraConfigDefaults.IRIDIUM_ROTOR_MAX_DURABILITY;
        int remaining = Math.max(0, max - stack.getDamageValue());
        tooltip.add(
                Component.translatable(
                                "tooltip.ecera.iridium_rotor.stats",
                                EceraConfigDefaults.IRIDIUM_ROTOR_RATING,
                                EceraConfigDefaults.IRIDIUM_ROTOR_MAX_SAFE_WIND)
                        .withStyle(ChatFormatting.AQUA));
        tooltip.add(
                Component.translatable(
                                "tooltip.ecera.iridium_rotor.durability",
                                remaining,
                                max,
                                String.format(Locale.ROOT, "%.1f", remaining / 3600.0))
                        .withStyle(ChatFormatting.GRAY));
    }
}
