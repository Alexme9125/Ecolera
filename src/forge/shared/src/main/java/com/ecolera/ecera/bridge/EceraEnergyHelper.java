package com.ecolera.ecera.bridge;

import com.ecolera.ecera.api.EceraMachineUpgrade;
import com.ecolera.ecera.api.EceraSolarHelmet;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.giant.GiantUpgradeProfile;
import com.machinera.mhera.content.UpgradeIds;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.power.EuItems;
import com.machinera.mhera.platform.CapabilityFacade;
import com.machinera.mhera.world.MachineAutomation;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

/**
 * Shared Machinera energy, portable electric item, and upgrade helpers for Forge 1.19.2 block
 * entities and items.
 */
public final class EceraEnergyHelper {

    public static final Set<CapabilityFacade.Face> ALL_FACES =
            Set.copyOf(EnumSet.allOf(CapabilityFacade.Face.class));

    public static final EnergyGraph.Ports ALL_OUTPUT_PORTS =
            new EnergyGraph.Ports(Set.of(), ALL_FACES, false);

    public static final EnergyGraph.Ports ALL_INPUT_PORTS =
            new EnergyGraph.Ports(ALL_FACES, Set.of(), false);

    public static final EnergyGraph.Ports NO_PORTS =
            new EnergyGraph.Ports(Set.of(), Set.of(), false);

    private EceraEnergyHelper() {}

    /** Converts a Minecraft {@link Direction} to Machinera's {@link CapabilityFacade.Face}. */
    public static CapabilityFacade.Face toFace(Direction dir) {
        return switch (dir) {
            case DOWN -> CapabilityFacade.Face.DOWN;
            case UP -> CapabilityFacade.Face.UP;
            case NORTH -> CapabilityFacade.Face.NORTH;
            case SOUTH -> CapabilityFacade.Face.SOUTH;
            case WEST -> CapabilityFacade.Face.WEST;
            case EAST -> CapabilityFacade.Face.EAST;
        };
    }

    /** Returns whether {@code stack} accepts charging from a charger of voltage tier {@code tier}. */
    public static boolean acceptsCharge(ItemStack stack, int tier, boolean relaxOwnHelmetTier) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (relaxOwnHelmetTier
                && stack.getItem() instanceof EceraSolarHelmet helmet
                && helmet.relaxesSolarPanelChargeTier()) {
            return true;
        }
        return EuItems.acceptsCharge(stack, tier);
    }

    /**
     * Charges an Machinera or Ecolera electric item stack up to {@code offer} EU.
     *
     * @param relaxOwnHelmetTier when {@code true}, Ecolera solar panels can charge any Ecolera
     *     solar helmet regardless of tier difference
     */
    public static double chargeStack(
            ItemStack stack, double offer, int chargerTier, boolean relaxOwnHelmetTier) {
        if (stack == null || stack.isEmpty() || stack.getCount() != 1 || offer <= 0.0) {
            return 0.0;
        }
        if (relaxOwnHelmetTier
                && stack.getItem() instanceof EceraSolarHelmet helmet
                && helmet.relaxesSolarPanelChargeTier()) {
            int effectiveTier = Math.max(chargerTier, helmet.eceraTier(stack));
            return helmet.eceraCharge(stack, offer, effectiveTier, false, false);
        }
        return EuItems.charge(stack, offer, chargerTier);
    }

    /** Discharges up to {@code requested} EU from an Machinera battery or electric provider item. */
    public static double dischargeStack(
            ItemStack stack, double requested, double bufferCapacity, int machineTier) {
        if (stack == null || stack.isEmpty() || requested <= 0.0) {
            return 0.0;
        }
        return EuItems.discharge(stack, requested, bufferCapacity, machineTier);
    }

    /** Returns whether {@code stack} can supply discharge power into a machine of {@code tier}. */
    public static boolean canDischarge(ItemStack stack, int tier) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return EuItems.canDischarge(stack, tier);
    }

    /** Returns whether {@code stack} is any supported machine upgrade item (electrical + fluid). */
    public static boolean isUpgradeItem(ItemStack stack) {
        return isUpgradeItem(stack, true, true, false);
    }

    /**
     * Returns whether {@code stack} is an accepted machine upgrade item for a machine with the
     * given electrical, fluid, and PV solar capabilities.
     */
    public static boolean isUpgradeItem(
            ItemStack stack, boolean allowElectrical, boolean allowFluid, boolean allowPvSolar) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof EceraMachineUpgrade custom) {
            return custom.isAcceptedBy(stack, allowElectrical, allowFluid, allowPvSolar);
        }
        String id = EceraBridgePlatform.itemId(stack);
        if (EceraIds.PV_POWER_UPGRADE_ID.equals(id)) {
            return allowPvSolar;
        }
        if (UpgradeIds.FLUID_EJECTOR.equals(id) || UpgradeIds.FLUID_PULLING.equals(id)) {
            return allowFluid;
        }
        if (UpgradeIds.TRANSFORMER.equals(id) || UpgradeIds.ENERGY_STORAGE.equals(id)) {
            return allowElectrical;
        }
        if (UpgradeIds.REDSTONE_INVERTER.equals(id)) {
            return true;
        }
        return MachineAutomation.isProcessingUpgrade(stack);
    }

    /**
     * Summarizes installed Machinera and {@link EceraMachineUpgrade} processing upgrades into a
     * {@link GiantUpgradeProfile}.
     */
    public static GiantUpgradeProfile readUpgradeProfile(List<ItemStack> upgradeStacks) {
        var installed = MachineAutomation.installed(upgradeStacks);
        int oc = installed.overclockers();
        int tf = installed.transformers();
        int es = installed.storage();
        for (var stack : upgradeStacks) {
            if (!stack.isEmpty() && stack.getItem() instanceof EceraMachineUpgrade custom) {
                oc += Math.max(0, custom.overclockerValue(stack));
                tf += Math.max(0, custom.transformerValue(stack));
                es += Math.max(0, custom.storageValue(stack));
            }
        }
        return new GiantUpgradeProfile(oc, tf, es);
    }

    /** Sums additive daytime PV EU/t bonuses from custom {@link EceraMachineUpgrade} stacks. */
    public static double customPvSolarBonusEuPerTick(List<ItemStack> upgradeStacks) {
        double bonus = 0.0;
        for (var stack : upgradeStacks) {
            if (!stack.isEmpty() && stack.getItem() instanceof EceraMachineUpgrade custom) {
                double val = custom.pvSolarBonusEuPerTick(stack);
                if (Double.isFinite(val) && val > 0.0) {
                    bonus += val;
                }
            }
        }
        return bonus;
    }

    /** Returns {@code true} if any stack in {@code upgradeStacks} is a redstone inverter upgrade. */
    public static boolean hasRedstoneInverter(List<ItemStack> upgradeStacks) {
        for (var stack : upgradeStacks) {
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.getItem() instanceof EceraMachineUpgrade custom
                    && custom.isRedstoneInverter(stack)) {
                return true;
            }
            if (UpgradeIds.REDSTONE_INVERTER.equals(EceraBridgePlatform.itemId(stack))) {
                return true;
            }
        }
        return false;
    }
}
