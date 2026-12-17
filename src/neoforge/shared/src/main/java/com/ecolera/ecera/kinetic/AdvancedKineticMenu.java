package com.ecolera.ecera.kinetic;

import static com.ecolera.ecera.kinetic.RotorReadout.*;

import com.ecolera.ecera.common.kinetic.KineticMachineTier;
import com.ecolera.ecera.common.kinetic.KineticTierRegistry;
import com.ecolera.ecera.common.kinetic.KineticTierSpec;
import com.ecolera.ecera.common.kinetic.RotorWearAccumulator;
import com.ecolera.ecera.config.EceraConfig;
import com.ecolera.ecera.solar.EceraDataSync;
import com.ecolera.ecera.solar.SolarKineticModule;
import com.machinera.mhera.gui.DeviceAccessMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Container menu for all Advanced Wind &amp; Water Kinetic Generators, synchronized with KU/t,
 * wind/flow readings, rotor durability, machine tier badge, and Machinera side-access permissions.
 */
public final class AdvancedKineticMenu extends DeviceAccessMenu {

    // Keep the two stored-FE halves in their original positions. Generation tops out at 16,384
    // FE/t.
    private static final int GENERATION = 11;
    private static final int OUTPUT_PERCENT = GENERATION + 1, WEAR_PERCENT = GENERATION + 2;
    private static final int DATA_SLOTS = WEAR_PERCENT + 1;

    private final Container container;
    private final AdvancedKineticBlockEntity blockEntity;
    private final AdvancedKineticBlockEntity filterHint;
    private final ContainerData data;

    /** Client constructor invoked via {@code IMenuTypeExtension}. */
    public AdvancedKineticMenu(int containerId, Inventory playerInv, RegistryFriendlyByteBuf buf) {
        this(containerId, playerInv, null, resolveClientEntity(playerInv, buf.readBlockPos()));
    }

    private static AdvancedKineticBlockEntity resolveClientEntity(
            Inventory playerInv, BlockPos pos) {
        if (playerInv.player.level().getBlockEntity(pos)
                instanceof AdvancedKineticBlockEntity kinetic) {
            return kinetic;
        }
        return null;
    }

    /** Server constructor. */
    public AdvancedKineticMenu(
            int containerId, Inventory playerInv, AdvancedKineticBlockEntity blockEntity) {
        this(containerId, playerInv, blockEntity, blockEntity);
    }

    private AdvancedKineticMenu(
            int containerId,
            Inventory playerInv,
            AdvancedKineticBlockEntity serverEntity,
            AdvancedKineticBlockEntity filterHint) {
        super(
                SolarKineticModule.KINETIC_GENERATOR_MENU.get(),
                containerId,
                playerInv,
                serverEntity);
        this.blockEntity = serverEntity;
        this.filterHint = filterHint;
        this.container = serverEntity != null ? serverEntity : new SimpleContainer(1);
        this.data =
                serverEntity != null
                        ? new KineticData(serverEntity)
                        : new SimpleContainerData(DATA_SLOTS);

        // The active rotor well is shared by shaft and integrated models.
        addSlot(
                new Slot(this.container, AdvancedKineticBlockEntity.SLOT_ROTOR, ROTOR_X, ROTOR_Y) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return filterHint == null || filterHint.acceptsRotor(stack);
                    }

                    @Override
                    public int getMaxStackSize() {
                        return 1;
                    }
                });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(
                        new Slot(
                                playerInv,
                                col + row * 9 + 9,
                                INVENTORY_X + col * 18,
                                INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInv, col, INVENTORY_X + col * 18, HOTBAR));
        }

        addDataSlots(this.data);
        addAccessData();
    }

    RotorReadout readout() {
        var state =
                switch (status()) {
                    case NO_ROTOR -> State.NO_ROTOR;
                    case NO_WATER -> State.NO_WATER;
                    case OBSTRUCTED -> State.OBSTRUCTED;
                    case RUNNING -> State.RUNNING;
                    case OVERWIND -> State.OVERWIND;
                };
        var spec = kineticTierSpec();
        double wear = EceraConfig.kineticWearMultiplier(spec);
        if (state == State.OVERWIND) wear *= RotorWearAccumulator.OVERWIND_BASE_WEAR;
        double hours = wear > 0 ? rotorRemaining() / wear / 3600.0 : 0;
        return new RotorReadout(
                spec,
                isWaterType(),
                environmentReading(),
                rotorPercent(),
                hours,
                rotorRemaining(),
                rotorMax(),
                state,
                data.get(GENERATION),
                data.get(OUTPUT_PERCENT),
                data.get(WEAR_PERCENT));
    }

    /** Reassembles both 16-bit halves, including on clients using signed menu data. */
    public int storedFe() {
        return (data.get(GENERATION - 2) & 0xffff) | ((data.get(GENERATION - 1) & 0xffff) << 16);
    }

    /** Filled pixels in the integrated generator's energy gauge. */
    public int energyWidth() {
        int capacity = kineticTier().capacityFe();
        return capacity == 0 || storedFe() <= 0
                ? 0
                : (int)
                        Math.min(
                                ENERGY_WIDTH,
                                Math.max(1, (long) ENERGY_WIDTH * storedFe() / capacity));
    }

    public int currentKu() {
        return Math.max(0, data.get(0));
    }

    public int environmentReading() {
        return Math.max(0, data.get(1));
    }

    public AdvancedKineticPhysics.Status status() {
        int ord = data.get(2);
        var values = AdvancedKineticPhysics.Status.values();
        return ord >= 0 && ord < values.length
                ? values[ord]
                : AdvancedKineticPhysics.Status.NO_ROTOR;
    }

    public KineticTierSpec kineticTierSpec() {
        return KineticTierRegistry.DEFAULT.byIndex(data.get(3));
    }

    public KineticMachineTier kineticTier() {
        KineticMachineTier legacy = kineticTierSpec().legacyTier();
        return legacy != null ? legacy : KineticMachineTier.DURABLE;
    }

    public boolean isWaterType() {
        return data.get(4) != 0;
    }

    public int rotorRemaining() {
        return Math.max(0, EceraDataSync.combine32(data.get(5), data.get(6)));
    }

    public int rotorMax() {
        return Math.max(0, EceraDataSync.combine32(data.get(7), data.get(8)));
    }

    public double rotorPercent() {
        int max = rotorMax();
        return max <= 0 ? 0.0 : (rotorRemaining() * 100.0) / max;
    }

    public int scaledDurability(int barWidth) {
        int max = rotorMax();
        int rem = rotorRemaining();
        if (barWidth <= 0 || max <= 0 || rem <= 0) {
            return 0;
        }
        return (int) Math.min(barWidth, ((long) rem * barWidth) / max);
    }

    @Override
    public boolean stillValid(Player player) {
        return blockEntity == null || blockEntity.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int invStart = 1;
        int invEnd = invStart + 27;
        int hotbarEnd = invEnd + 9;

        if (index == 0) {
            if (!moveItemStackTo(stack, invStart, hotbarEnd, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            boolean accepts = filterHint == null || filterHint.acceptsRotor(stack);
            if (accepts && moveItemStackTo(stack, 0, 1, false)) {
                // placed rotor
            } else if (index < invEnd) {
                if (!moveItemStackTo(stack, invEnd, hotbarEnd, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(stack, invStart, invEnd, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == copy.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return copy;
    }

    private record KineticData(AdvancedKineticBlockEntity entity) implements ContainerData {
        @Override
        public int get(int index) {
            int rem = entity.getRotorRemainingDurability();
            int max = entity.getRotorMaxDurability();
            return switch (index) {
                case 0 -> entity.getCurrentKu();
                case OUTPUT_PERCENT -> (int) Math.round(100 * entity.configuredOutputMultiplier());
                case WEAR_PERCENT -> (int) Math.round(100 * entity.configuredWearMultiplier());
                case GENERATION ->
                        entity instanceof IntegratedKineticBlockEntity generator
                                ? generator.generation()
                                : 0;
                case 1 -> entity.getEnvironmentReading();
                case 2 -> entity.getStatus().ordinal();
                case 3 -> {
                    int idx = KineticTierRegistry.DEFAULT.indexOf(entity.getKineticTierSpec());
                    yield idx >= 0 ? idx : KineticMachineTier.DURABLE.ordinal();
                }
                case 4 -> entity.isWaterType() ? 1 : 0;
                case 5 -> EceraDataSync.lo16(rem);
                case 6 -> EceraDataSync.hi16(rem);
                case 7 -> EceraDataSync.lo16(max);
                case 8 -> EceraDataSync.hi16(max);
                case 9, 10 ->
                        entity instanceof IntegratedKineticBlockEntity generator
                                ? (generator.dynamo.stored() >>> (16 * (index - 9))) & 0xffff
                                : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return DATA_SLOTS;
        }
    }
}
