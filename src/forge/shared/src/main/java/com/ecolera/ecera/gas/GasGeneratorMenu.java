package com.ecolera.ecera.gas;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.bridge.EceraEnergyHelper;
import com.ecolera.ecera.common.gas.GasFuelDefinition;
import com.ecolera.ecera.common.gas.GasFuelRegistry;
import com.ecolera.ecera.common.gas.GasFuelSpec;
import com.ecolera.ecera.common.gas.GasGeneratorEngine;
import com.machinera.mhera.gui.DeviceAccessMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Menu for the Gas Generator aligned to {@code assets-gen/gui_coordinates.json}. */
public final class GasGeneratorMenu extends DeviceAccessMenu {

    private final BlockPos pos;
    private final ContainerData data;

    public GasGeneratorMenu(int id, Inventory playerInv, FriendlyByteBuf buf) {
        this(
                id,
                playerInv,
                buf.readBlockPos(),
                null,
                createClientHandler(),
                new SimpleContainerData(9));
    }

    public GasGeneratorMenu(
            int id, Inventory playerInv, GasGeneratorBlockEntity be, ContainerData data) {
        this(id, playerInv, be.getBlockPos(), be, be.inventory(), data);
    }

    private GasGeneratorMenu(
            int id,
            Inventory playerInv,
            BlockPos pos,
            @Nullable BlockEntity device,
            IItemHandler handler,
            ContainerData data) {
        super(GasRegistry.GAS_GENERATOR_MENU.get(), id, playerInv, device);
        this.pos = pos;
        this.data = data;
        addDataSlots(data);
        addAccessData();

        addSlot(new SlotItemHandler(handler, GasGeneratorBlockEntity.SLOT_GAS_IN, 45, 21));
        addSlot(
                new SlotItemHandler(handler, GasGeneratorBlockEntity.SLOT_GAS_OUT, 45, 57) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
        addSlot(new SlotItemHandler(handler, GasGeneratorBlockEntity.SLOT_CHARGE, 135, 23));
        addSlot(new SlotItemHandler(handler, GasGeneratorBlockEntity.SLOT_IO, 156, 23));

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInv, col, 8 + col * 18, 142));
        }
    }

    public int storedFe() {
        return data.get(0);
    }

    public int gasMb() {
        return data.get(1);
    }

    public @Nullable GasFuelSpec currentFuel() {
        int ord = data.get(2);
        GasFuelSpec[] vals = GasFuelSpec.values();
        return ord >= 0 && ord < vals.length ? vals[ord] : null;
    }

    public int tankCapacityMb() {
        int cap = data.get(6);
        return cap > 0 ? cap : GasGeneratorEngine.GAS_TANK_CAPACITY_MB;
    }

    public int bufferCapacity() {
        int cap = data.get(7);
        return cap > 0 ? cap : (int) GasGeneratorEngine.FE_CAPACITY;
    }

    public int outputTier() {
        int tier = data.get(8);
        return tier > 0 ? tier : GasGeneratorEngine.OUTPUT_TIER;
    }

    public Fluid storedFluid() {
        int regId = data.get(5);
        if (regId > 0) {
            Fluid fluid = EceraBridgePlatform.fluidByRegistryId(regId);
            if (fluid != Fluids.EMPTY) {
                return fluid;
            }
        }
        GasFuelSpec legacy = currentFuel();
        return legacy != null ? EceraBridgePlatform.findFluid(legacy.fluidId()) : Fluids.EMPTY;
    }

    public Component storedFluidDisplayName() {
        Fluid fluid = storedFluid();
        if (fluid == Fluids.EMPTY) {
            return Component.translatable("gui.ecera.gas.empty");
        }
        String fid = EceraBridgePlatform.fluidId(fluid);
        GasFuelDefinition def = GasFuelRegistry.DEFAULT.byFluidId(fid).orElse(null);
        return EceraBridgePlatform.fuelDisplayName(def, fid);
    }

    public int generatingFe() {
        return data.get(3);
    }

    public boolean isActive() {
        return data.get(4) != 0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int machineSlots = GasGeneratorBlockEntity.TOTAL_SLOTS;
        if (index < machineSlots) {
            if (!moveItemStackTo(stack, machineSlots, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!moveItemStackTo(stack, GasGeneratorBlockEntity.SLOT_IO, machineSlots, false)
                    && !moveItemStackTo(stack, GasGeneratorBlockEntity.SLOT_CHARGE, GasGeneratorBlockEntity.SLOT_CHARGE + 1, false)
                    && !moveItemStackTo(stack, GasGeneratorBlockEntity.SLOT_GAS_IN, GasGeneratorBlockEntity.SLOT_GAS_IN + 1, false)) {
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

    private static ItemStackHandler createClientHandler() {
        return new ItemStackHandler(GasGeneratorBlockEntity.TOTAL_SLOTS) {
            @Override
            public int getSlotLimit(int slot) {
                return slot == GasGeneratorBlockEntity.SLOT_IO ? 4 : slot == GasGeneratorBlockEntity.SLOT_CHARGE ? 1 : super.getSlotLimit(slot);
            }

            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                return switch (slot) {
                    case GasGeneratorBlockEntity.SLOT_GAS_IN ->
                            FluidUtil.getFluidHandler(EceraBridgePlatform.copyWithCount(stack, 1))
                                    .isPresent();
                    case GasGeneratorBlockEntity.SLOT_IO -> GasGeneratorBlockEntity.isIoUpgrade(stack);
                    case GasGeneratorBlockEntity.SLOT_CHARGE ->
                            EceraEnergyHelper.acceptsCharge(
                                    stack, GasGeneratorEngine.OUTPUT_TIER, false);
                    default -> false;
                };
            }
        };
    }

    @Override
    public boolean stillValid(Player player) {
        return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }
}
