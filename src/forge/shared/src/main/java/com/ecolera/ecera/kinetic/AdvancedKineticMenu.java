package com.ecolera.ecera.kinetic;

import static com.ecolera.ecera.kinetic.RotorReadout.*;

import com.ecolera.ecera.bridge.EceraRotorHooks;
import com.ecolera.ecera.common.kinetic.KineticMachineTier;
import com.ecolera.ecera.common.kinetic.KineticTierRegistry;
import com.ecolera.ecera.common.kinetic.KineticTierSpec;
import com.ecolera.ecera.solar.SolarKineticRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

import org.jetbrains.annotations.NotNull;

/**
 * Menu for the Advanced Wind & Water Kinetic Generators aligned to {@code gui_coordinates.json}.
 */
public final class AdvancedKineticMenu extends AbstractContainerMenu {

    // Keep the two stored-FE halves in their original positions. Generation tops out at 16,384
    // FE/t.
    static final int GENERATION = 9;
    static final int OUTPUT_PERCENT = GENERATION + 1, WEAR_PERCENT = GENERATION + 2;
    static final int DATA_SLOTS = WEAR_PERCENT + 1;
    private final BlockPos pos;
    private final ContainerData data;

    public AdvancedKineticMenu(int id, Inventory playerInv, FriendlyByteBuf buf) {
        this(
                id,
                playerInv,
                buf.readBlockPos(),
                new ItemStackHandler(1) {
                    @Override
                    public int getSlotLimit(int slot) {
                        return 1;
                    }

                    @Override
                    public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                        return EceraRotorHooks.isRotor(stack);
                    }
                },
                new SimpleContainerData(DATA_SLOTS));
    }

    public AdvancedKineticMenu(
            int id, Inventory playerInv, AdvancedKineticBlockEntity gen, ContainerData data) {
        this(id, playerInv, gen.getBlockPos(), gen.rotorSlot(), data);
    }

    private AdvancedKineticMenu(
            int id, Inventory playerInv, BlockPos pos, IItemHandler handler, ContainerData data) {
        super(SolarKineticRegistry.ADVANCED_KINETIC_MENU.get(), id);
        this.pos = pos;
        this.data = data;
        addDataSlots(data);

        // The active rotor well is shared by shaft and integrated models.
        addSlot(new SlotItemHandler(handler, 0, ROTOR_X, ROTOR_Y));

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
    }

    RotorReadout readout() {
        var state =
                switch (statusCode()) {
                    case AdvancedKineticBlockEntity.STATUS_OK -> State.RUNNING;
                    case AdvancedKineticBlockEntity.STATUS_OVERWIND -> State.OVERWIND;
                    case AdvancedKineticBlockEntity.STATUS_NO_WATER -> State.NO_WATER;
                    case AdvancedKineticBlockEntity.STATUS_OBSTRUCTED -> State.OBSTRUCTED;
                    default -> State.NO_ROTOR;
                };
        return new RotorReadout(
                tierSpec(),
                isWater(),
                windOrFlow(),
                rotorLifePercent(),
                rotorRemainingHours(),
                0,
                0,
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
        int capacity = tier().capacityFe();
        return capacity == 0 || storedFe() <= 0
                ? 0
                : (int)
                        Math.min(
                                ENERGY_WIDTH,
                                Math.max(1, (long) ENERGY_WIDTH * storedFe() / capacity));
    }

    public int currentKu() {
        return data.get(0);
    }

    public int windOrFlow() {
        return data.get(1);
    }

    public int statusCode() {
        return data.get(2);
    }

    public double rotorLifePercent() {
        return data.get(3) / 10.0;
    }

    public double rotorRemainingHours() {
        return data.get(4) / 10.0;
    }

    public boolean isWater() {
        return data.get(5) != 0;
    }

    public KineticTierSpec tierSpec() {
        return KineticTierRegistry.DEFAULT.byIndex(data.get(6));
    }

    public KineticMachineTier tier() {
        KineticMachineTier legacy = tierSpec().legacyTier();
        return legacy != null ? legacy : KineticMachineTier.DURABLE;
    }

    public boolean hasRotor() {
        return slots.get(0).hasItem();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index == 0) {
            if (!moveItemStackTo(stack, 1, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!moveItemStackTo(stack, 0, 1, false)) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }
}
