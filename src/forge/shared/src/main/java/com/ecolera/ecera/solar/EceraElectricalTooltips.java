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

/** Appends standardized electrical parameter tooltips to all Ecolera FE-powered machine blocks. */
public final class EceraElectricalTooltips {
    private EceraElectricalTooltips() {}

    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem blockItem)) {
            return;
        }
        List<Component> tooltip = event.getToolTip();
        Block block = blockItem.getBlock();
        if (block instanceof com.machinera.mhera.power.PowerCable || block instanceof com.machinera.mhera.logistics.TransportBlock) {
                com.ecolera.ecera.fusion.Conduits.tooltip(com.ecolera.ecera.bridge.EceraBridgePlatform.blockId(block), tooltip);
            } else if (block instanceof SolarPanelBlock solarBlock) {
            int outTier = SolarPanelBlockEntity.configuredTier(solarBlock.solarTierSpec());
            appendElectricalLine(tooltip, (long) SolarTier.outputLimit(outTier));
        } else if (block instanceof com.ecolera.ecera.fusion.FusionBlock fusion) {
            tooltip.add(fusion.specification().withStyle(ChatFormatting.AQUA));
        } else if (block instanceof com.ecolera.ecera.dynamo.DynamoBlock dynamo) {
            tooltip.add(dynamo.rating().withStyle(ChatFormatting.GRAY));
        } else if (block instanceof com.ecolera.ecera.storage.StorageBlock storage && storage.isEnergyHub()) {
            tooltip.add(Component.translatable("tooltip.ecera.energy_hub").withStyle(ChatFormatting.GRAY));
        } else if (block instanceof QuantumGeneratorBlock) {
            tooltip.add(
                    Component.translatable("tooltip.ecera.electrical.machine", "0–8,388,608")
                            .withStyle(ChatFormatting.GRAY));
        } else if (block instanceof MolecularTransformerBlock) {
            tooltip.add(
                    Component.translatable("tooltip.ecera.electrical.unlimited")
                            .withStyle(ChatFormatting.GRAY));
        } else if (block instanceof GiantMachineBlock giant) {
            appendElectricalLine(tooltip, giant.machineType().spec().baseInputLimit(EceraConfig.giantMaxBatchPerLane()));
        } else if (block instanceof GasMachineBlock.Powered) {
            int tier = block == GasRegistry.GAS_GENERATOR.get() ? 2 : 1;
            appendElectricalLine(tooltip, tier == 2 ? 512L : 4096L);
        }
    }

    private static void appendElectricalLine(List<Component> tooltip, long rate) {
        tooltip.add(
                Component.translatable(
                                "tooltip.ecera.electrical.machine",
                                Long.toString(rate))
                        .withStyle(ChatFormatting.GRAY));
    }
}
