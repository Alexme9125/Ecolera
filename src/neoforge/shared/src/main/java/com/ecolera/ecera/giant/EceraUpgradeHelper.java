package com.ecolera.ecera.giant;

import com.ecolera.ecera.api.EceraMachineUpgrade;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.giant.GiantUpgradeProfile;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.content.ProcessingUpgrades;
import com.machinera.mhera.content.UpgradeIds;
import com.machinera.mhera.world.MachineAutomation;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Shared Machinera upgrade parsing and routed item/fluid automation executor for Ecolera's Giant
 * Machines and Gas/Biogas Machines.
 */
public final class EceraUpgradeHelper {

    public static final String OVERCLOCKER = UpgradeIds.OVERCLOCKER;
    public static final String TRANSFORMER = UpgradeIds.TRANSFORMER;
    public static final String ENERGY_STORAGE = UpgradeIds.ENERGY_STORAGE;
    public static final String EJECTOR = UpgradeIds.EJECTOR;
    public static final String ADVANCED_EJECTOR = UpgradeIds.ADVANCED_EJECTOR;
    public static final String PULLING = UpgradeIds.PULLING;
    public static final String ADVANCED_PULLING = UpgradeIds.ADVANCED_PULLING;
    public static final String FLUID_EJECTOR = UpgradeIds.FLUID_EJECTOR;
    public static final String FLUID_PULLING = UpgradeIds.FLUID_PULLING;
    public static final String REDSTONE_INVERTER = UpgradeIds.REDSTONE_INVERTER;
    public static final String PV_POWER = EceraIds.PV_POWER_UPGRADE_ID;

    /** Represents one physical world port face through which upgrades may push/pull. */
    public record PortEndpoint(
            BlockEntity hostEntity,
            BlockPos pos,
            Direction outwardFace,
            boolean allowsInput,
            boolean allowsOutput) {}

    private EceraUpgradeHelper() {}

    /** Returns {@code true} if {@code stack} is an accepted machine upgrade. */
    public static boolean isAcceptedUpgrade(
            ItemStack stack, boolean allowElectrical, boolean allowFluid) {
        return isAcceptedUpgrade(stack, allowElectrical, allowFluid, false);
    }

    /**
     * Returns {@code true} if {@code stack} is an accepted machine upgrade (built-in Machinera/PV
     * upgrades or any addon item implementing {@link EceraMachineUpgrade}).
     */
    public static boolean isAcceptedUpgrade(
            ItemStack stack, boolean allowElectrical, boolean allowFluid, boolean allowPvSolar) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof EceraMachineUpgrade custom) {
            return custom.isAcceptedBy(stack, allowElectrical, allowFluid, allowPvSolar);
        }
        return switch (GiantGasPlatform.itemId(stack)) {
            case OVERCLOCKER,
                    EJECTOR,
                    ADVANCED_EJECTOR,
                    PULLING,
                    ADVANCED_PULLING,
                    REDSTONE_INVERTER ->
                    true;
            case TRANSFORMER, ENERGY_STORAGE -> allowElectrical;
            case FLUID_EJECTOR, FLUID_PULLING -> allowFluid;
            case PV_POWER -> allowPvSolar;
            default -> false;
        };
    }

    /** Counts Overclocker, Transformer, and Energy Storage upgrades across {@code upgradeSlots}. */
    public static GiantUpgradeProfile readProfile(List<ItemStack> upgradeSlots) {
        int oc = 0;
        int tf = 0;
        int es = 0;
        for (ItemStack stack : upgradeSlots) {
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.getItem() instanceof EceraMachineUpgrade custom) {
                oc += Math.max(0, custom.overclockerValue(stack));
                tf += Math.max(0, custom.transformerValue(stack));
                es += Math.max(0, custom.storageValue(stack));
                continue;
            }
            switch (GiantGasPlatform.itemId(stack)) {
                case OVERCLOCKER -> oc += stack.getCount();
                case TRANSFORMER -> tf += stack.getCount();
                case ENERGY_STORAGE -> es += stack.getCount();
                default -> {}
            }
        }
        return new GiantUpgradeProfile(oc, tf, es);
    }

    /** Returns {@code true} if {@code stack} is a Water Gas Machine PV Power Upgrade. */
    public static boolean isPvPowerUpgrade(ItemStack stack) {
        return stack != null
                && !stack.isEmpty()
                && PV_POWER.equals(GiantGasPlatform.itemId(stack));
    }

    /** Counts installed built-in PV Power Upgrades across {@code upgradeSlots}. */
    public static int countPvPowerUpgrades(List<ItemStack> upgradeSlots) {
        int total = 0;
        for (ItemStack stack : upgradeSlots) {
            if (isPvPowerUpgrade(stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /** Sums additive daytime PV EU/t bonuses from custom {@link EceraMachineUpgrade} stacks. */
    public static double customPvSolarBonusEuPerTick(List<ItemStack> upgradeSlots) {
        double bonus = 0.0;
        for (ItemStack stack : upgradeSlots) {
            if (!stack.isEmpty() && stack.getItem() instanceof EceraMachineUpgrade custom) {
                double val = custom.pvSolarBonusEuPerTick(stack);
                if (Double.isFinite(val) && val > 0.0) {
                    bonus += val;
                }
            }
        }
        return bonus;
    }

    /** Returns {@code true} if at least one Redstone Inverter Upgrade is installed. */
    public static boolean hasRedstoneInverter(List<ItemStack> upgradeSlots) {
        for (ItemStack stack : upgradeSlots) {
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.getItem() instanceof EceraMachineUpgrade custom
                    && custom.isRedstoneInverter(stack)) {
                return true;
            }
            if (REDSTONE_INVERTER.equals(GiantGasPlatform.itemId(stack))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Runs item ejector and pulling upgrades across the specified endpoints (respecting port
     * permissions and Machinera opposing pipe nozzle backoff via {@link MachineAccess#allowsUpgrade}).
     */
    public static boolean executeItemUpgrades(
            ServerLevel level,
            List<ItemStack> upgradeSlots,
            List<PortEndpoint> endpoints,
            Container inventory,
            int[] inputSlots,
            int[] outputSlots,
            Predicate<ItemStack> validInput) {
        boolean changed = false;
        for (ItemStack upgrade : upgradeSlots) {
            if (upgrade.isEmpty()) {
                continue;
            }
            boolean eject;
            boolean pull;
            List<Direction> allowedFaces;
            int limit;
            if (upgrade.getItem() instanceof EceraMachineUpgrade custom) {
                eject = custom.isItemEjector(upgrade);
                pull = custom.isItemPuller(upgrade);
                if (!eject && !pull) {
                    continue;
                }
                List<Direction> customFaces = custom.allowedFaces(upgrade);
                allowedFaces =
                        customFaces != null ? customFaces : List.of(Direction.values());
                limit = Math.max(1, custom.itemTransferLimit(upgrade));
            } else {
                String id = GiantGasPlatform.itemId(upgrade);
                eject = EJECTOR.equals(id) || ADVANCED_EJECTOR.equals(id);
                pull = PULLING.equals(id) || ADVANCED_PULLING.equals(id);
                if (!eject && !pull) {
                    continue;
                }
                allowedFaces = MachineAutomation.faces(upgrade);
                limit = ProcessingUpgrades.transferLimit(upgrade.getCount());
            }
            for (PortEndpoint ep : endpoints) {
                if (!allowedFaces.contains(ep.outwardFace())) {
                    continue;
                }
                BlockPos neighbor = ep.pos().relative(ep.outwardFace());
                Direction targetFace = ep.outwardFace().getOpposite();
                if (eject
                        && ep.allowsOutput()
                        && MachineAccess.allowsUpgrade(
                                ep.hostEntity(), ep.outwardFace(), true, false)) {
                    changed |= ejectItems(level, neighbor, targetFace, inventory, outputSlots, limit);
                }
                if (pull
                        && ep.allowsInput()
                        && MachineAccess.allowsUpgrade(
                                ep.hostEntity(), ep.outwardFace(), false, false)) {
                    changed |=
                            pullItems(
                                    level,
                                    neighbor,
                                    targetFace,
                                    inventory,
                                    inputSlots,
                                    limit,
                                    validInput);
                }
            }
        }
        return changed;
    }

    /**
     * Runs fluid ejector and pulling upgrades across the specified endpoints, honoring port
     * permissions and opposing fluid pipe nozzle backoff.
     */
    public static boolean executeFluidUpgrades(
            ServerLevel level,
            List<ItemStack> upgradeSlots,
            List<PortEndpoint> endpoints,
            Predicate<String> pullFluidFilter,
            BiFunction<String, Integer, Integer> insertPulledFluid,
            IntSupplier pullRoomSupplier,
            Supplier<String> ejectFluidIdSupplier,
            IntSupplier ejectAvailableSupplier,
            IntConsumer consumeEjectedFluid) {
        boolean changed = false;
        for (ItemStack upgrade : upgradeSlots) {
            if (upgrade.isEmpty()) {
                continue;
            }
            boolean eject;
            boolean pull;
            List<Direction> allowedFaces;
            int rateMb;
            if (upgrade.getItem() instanceof EceraMachineUpgrade custom) {
                eject = custom.isFluidEjector(upgrade);
                pull = custom.isFluidPuller(upgrade);
                if (!eject && !pull) {
                    continue;
                }
                List<Direction> customFaces = custom.allowedFaces(upgrade);
                allowedFaces =
                        customFaces != null ? customFaces : List.of(Direction.values());
                rateMb = Math.max(1, custom.fluidTransferBudgetMb(upgrade));
            } else {
                String id = GiantGasPlatform.itemId(upgrade);
                eject = FLUID_EJECTOR.equals(id);
                pull = FLUID_PULLING.equals(id);
                if (!eject && !pull) {
                    continue;
                }
                allowedFaces = MachineAutomation.faces(upgrade);
                rateMb = Math.min(8_000, 1_000 * Math.max(1, upgrade.getCount()));
            }
            for (PortEndpoint ep : endpoints) {
                if (!allowedFaces.contains(ep.outwardFace())) {
                    continue;
                }
                BlockPos neighbor = ep.pos().relative(ep.outwardFace());
                Direction targetFace = ep.outwardFace().getOpposite();
                if (eject
                        && ep.allowsOutput()
                        && ejectFluidIdSupplier != null
                        && ejectAvailableSupplier != null
                        && MachineAccess.allowsUpgrade(
                                ep.hostEntity(), ep.outwardFace(), true, true)) {
                    String fid = ejectFluidIdSupplier.get();
                    int avail = ejectAvailableSupplier.getAsInt();
                    if (fid != null && !fid.isEmpty() && avail > 0) {
                        int pushed =
                                GiantGasPlatform.pushFluidToNeighbor(
                                        level, neighbor, targetFace, fid, Math.min(avail, rateMb));
                        if (pushed > 0) {
                            consumeEjectedFluid.accept(pushed);
                            changed = true;
                        }
                    }
                }
                if (pull
                        && ep.allowsInput()
                        && pullFluidFilter != null
                        && pullRoomSupplier != null
                        && MachineAccess.allowsUpgrade(
                                ep.hostEntity(), ep.outwardFace(), false, true)) {
                    int room = pullRoomSupplier.getAsInt();
                    if (room > 0) {
                        var pulled =
                                GiantGasPlatform.pullFluidFromNeighbor(
                                        level,
                                        neighbor,
                                        targetFace,
                                        pullFluidFilter,
                                        Math.min(room, rateMb));
                        if (pulled != null && pulled.amountMb() > 0) {
                            int accepted =
                                    insertPulledFluid.apply(pulled.fluidId(), pulled.amountMb());
                            if (accepted > 0) {
                                changed = true;
                            }
                        }
                    }
                }
            }
        }
        return changed;
    }

    private static boolean ejectItems(
            ServerLevel level,
            BlockPos neighbor,
            Direction targetFace,
            Container inventory,
            int[] outputSlots,
            int limit) {
        int remaining = limit;
        boolean movedAny = false;
        for (int slot : outputSlots) {
            if (remaining <= 0) {
                break;
            }
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack offered = stack.copyWithCount(Math.min(stack.getCount(), remaining));
            int moved = GiantGasPlatform.pushItemToNeighbor(level, neighbor, targetFace, offered);
            if (moved > 0) {
                inventory.removeItem(slot, moved);
                remaining -= moved;
                movedAny = true;
            }
        }
        return movedAny;
    }

    private static boolean pullItems(
            ServerLevel level,
            BlockPos neighbor,
            Direction targetFace,
            Container inventory,
            int[] inputSlots,
            int limit,
            Predicate<ItemStack> validInput) {
        if (inputSlots.length == 0 || limit <= 0) {
            return false;
        }
        // Collect partially filled slots sorted by ascending stack size so multi-lane machines
        // top up existing matching lanes evenly, while falling back to any empty lane so a single
        // partial lane never starves other empty lanes when different valid inputs exist.
        int[] partialSlots = new int[inputSlots.length];
        int partialCount = 0;
        int firstEmptySlot = -1;
        for (int slot : inputSlots) {
            ItemStack existing = inventory.getItem(slot);
            if (existing.isEmpty()) {
                if (firstEmptySlot < 0) {
                    firstEmptySlot = slot;
                }
            } else {
                int cap = Math.min(inventory.getMaxStackSize(), existing.getMaxStackSize());
                if (existing.getCount() < cap) {
                    partialSlots[partialCount++] = slot;
                }
            }
        }
        // Insertion sort partial slots by ascending count.
        for (int i = 1; i < partialCount; i++) {
            int keySlot = partialSlots[i];
            int keyCount = inventory.getItem(keySlot).getCount();
            int j = i - 1;
            while (j >= 0 && inventory.getItem(partialSlots[j]).getCount() > keyCount) {
                partialSlots[j + 1] = partialSlots[j];
                j--;
            }
            partialSlots[j + 1] = keySlot;
        }

        for (int i = 0; i < partialCount; i++) {
            int slot = partialSlots[i];
            ItemStack existing = inventory.getItem(slot);
            int space =
                    Math.min(inventory.getMaxStackSize(), existing.getMaxStackSize())
                            - existing.getCount();
            if (space <= 0) {
                continue;
            }
            Predicate<ItemStack> matchExisting =
                    candidate ->
                            validInput.test(candidate)
                                    && ItemStack.isSameItemSameComponents(candidate, existing);
            ItemStack pulled =
                    GiantGasPlatform.pullItemFromNeighbor(
                            level, neighbor, targetFace, Math.min(space, limit), matchExisting);
            if (!pulled.isEmpty()) {
                existing.grow(pulled.getCount());
                inventory.setChanged();
                return true;
            }
        }

        if (firstEmptySlot < 0) {
            return false;
        }
        int space = inventory.getMaxStackSize();
        if (space <= 0) {
            return false;
        }
        ItemStack pulled =
                GiantGasPlatform.pullItemFromNeighbor(
                        level, neighbor, targetFace, Math.min(space, limit), validInput);
        if (pulled.isEmpty()) {
            return false;
        }
        inventory.setItem(firstEmptySlot, pulled);
        return true;
    }

    /** Convenience helper checking a custom predicate on (slot, stack) for container insertion. */
    public static boolean canInsertIntoSlot(
            Container inv, int slot, ItemStack toInsert, BiPredicate<Integer, ItemStack> matcher) {
        if (toInsert.isEmpty() || !matcher.test(slot, toInsert)) {
            return false;
        }
        ItemStack current = inv.getItem(slot);
        if (current.isEmpty()) {
            return toInsert.getCount() <= toInsert.getMaxStackSize();
        }
        return ItemStack.isSameItemSameComponents(current, toInsert)
                && current.getCount() + toInsert.getCount() <= current.getMaxStackSize();
    }
}
