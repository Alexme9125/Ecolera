package com.ecolera.ecera.solar;

import com.ecolera.ecera.common.solar.SolarTier;
import com.ecolera.ecera.config.EceraConfig;
import com.ecolera.ecera.gas.GasMachineBlock;
import com.ecolera.ecera.gas.GasRegistry;
import com.ecolera.ecera.giant.GiantMachineBlock;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

/** Appends standardized electrical parameter tooltips to all Ecolera EU-powered machine blocks. */
public final class EceraElectricalTooltips {
    private EceraElectricalTooltips() {}

    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem blockItem)) {
            return;
        }
        List<Component> tooltip = event.getToolTip();
        Block block = blockItem.getBlock();
        if (block instanceof SolarPanelBlock solarBlock) {
            int outTier = SolarPanelBlockEntity.configuredTier(solarBlock.solarTierSpec());
            appendElectricalLine(tooltip, outTier);
        } else if (block instanceof QuantumGeneratorBlock) {
            tooltip.add(
                    Component.translatable("tooltip.ecera.electrical.machine", "1-6", "32-32768")
                            .withStyle(ChatFormatting.GRAY));
        } else if (block instanceof MolecularTransformerBlock) {
            tooltip.add(
                    Component.translatable("tooltip.ecera.electrical.unlimited")
                            .withStyle(ChatFormatting.GRAY));
        } else if (block instanceof GiantMachineBlock) {
            appendElectricalLine(tooltip, Math.max(1, EceraConfig.giantBaseTier()));
        } else if (block instanceof GasMachineBlock.Powered) {
            int tier = block == GasRegistry.GAS_GENERATOR.get() ? 2 : 1;
            appendElectricalLine(tooltip, tier);
        }
    }

    private static void appendElectricalLine(List<Component> tooltip, int tier) {
        long maxVoltage = Math.round(SolarTier.packetSize(tier));
        tooltip.add(
                Component.translatable(
                                "tooltip.ecera.electrical.machine",
                                Integer.toString(tier),
                                Long.toString(maxVoltage))
                        .withStyle(ChatFormatting.GRAY));
    }
}
