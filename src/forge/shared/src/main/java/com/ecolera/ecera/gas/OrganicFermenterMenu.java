package com.ecolera.ecera.gas;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.bridge.EceraEnergyHelper;
import com.ecolera.ecera.common.config.EceraIds;
import com.machinera.mhera.gui.DeviceAccessMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Menu for the Organic Fermenter aligned to {@code assets-gen/gui_coordinates.json}. */
public final class OrganicFermenterMenu extends DeviceAccessMenu {

    private final BlockPos pos;
    private final ContainerData data;

    public OrganicFermenterMenu(int id, Inventory playerInv, FriendlyByteBuf buf) {
        this(
                id,
                playerInv,
                buf.readBlockPos(),
                null,
                createClientHandler(),
                new SimpleContainerData(10));
    }

    public OrganicFermenterMenu(
            int id,
            Inventory playerInv,
            OrganicFermenterBlockEntity be,
            ContainerData data) {
        this(id, playerInv, be.getBlockPos(), be, be.inventory(), data);
    }

    private OrganicFermenterMenu(
            int id,
            Inventory playerInv,
            BlockPos pos,
            @Nullable BlockEntity device,
            IItemHandler handler,
            ContainerData data) {
        super(GasRegistry.ORGANIC_FERMENTER_MENU.get(), id, playerInv, device);
        this.pos = pos;
        this.data = data;
        addDataSlots(data);
        addAccessData();

        addSlot(new SlotItemHandler(handler, OrganicFermenterBlockEntity.SLOT_FOOD, 61, 21));
        addSlot(
                new SlotItemHandler(handler, OrganicFermenterBlockEntity.SLOT_CONTAINER_RETURN, 83, 21) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
        addSlot(new SlotItemHandler(handler, OrganicFermenterBlockEntity.SLOT_CULTURE_IN, 37, 21));
        addSlot(
                new SlotItemHandler(handler, OrganicFermenterBlockEntity.SLOT_CULTURE_OUT, 37, 57) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
        addSlot(new SlotItemHandler(handler, OrganicFermenterBlockEntity.SLOT_BIOGAS_IN, 131, 21));
        addSlot(
                new SlotItemHandler(handler, OrganicFermenterBlockEntity.SLOT_BIOGAS_OUT, 131, 57) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
        addSlot(new SlotItemHandler(handler, OrganicFermenterBlockEntity.SLOT_BATTERY, 83, 64));
        for (int i = 0; i < 4; i++) {
            addSlot(
                    new SlotItemHandler(
                            handler,
                            OrganicFermenterBlockEntity.SLOT_UPGRADE_START + i,
                            153,
                            19 + i * 18));
        }

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 98 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInv, col, 8 + col * 18, 156));
        }
    }

    public int storedEu() {
        return (data.get(0) & 0xFFFF) | ((data.get(1) & 0xFFFF) << 16);
    }

    public int capacityEu() {
        return Math.max(1, (data.get(2) & 0xFFFF) | ((data.get(3) & 0xFFFF) << 16));
    }

    public int cultureMb() {
        return data.get(4);
    }

    public int biogasMb() {
        return data.get(5);
    }

    public int progressPx() {
        return data.get(6);
    }

    public boolean isActive() {
        return data.get(7) != 0;
    }

    public Fluid inputFluid() {
        Fluid fluid = EceraBridgePlatform.fluidByRegistryId(data.get(8));
        return fluid == Fluids.EMPTY ? GasRegistry.CULTURE_MEDIUM.get() : fluid;
    }

    public Component inputFluidDisplayName() {
        Fluid fluid = EceraBridgePlatform.fluidByRegistryId(data.get(8));
        String fid = EceraBridgePlatform.fluidId(fluid);
        return fid.isEmpty()
                ? Component.translatable("gui.ecera.gas.culture_medium")
                : EceraBridgePlatform.fluidLabel(fid);
    }

    public Fluid outputFluid() {
        Fluid fluid = EceraBridgePlatform.fluidByRegistryId(data.get(9));
        return fluid == Fluids.EMPTY
                ? EceraBridgePlatform.findFluid(EceraIds.MHERA_BIOGAS_ID)
                : fluid;
    }

    public Component outputFluidDisplayName() {
        Fluid fluid = EceraBridgePlatform.fluidByRegistryId(data.get(9));
        String fid = EceraBridgePlatform.fluidId(fluid);
        return fid.isEmpty()
                ? Component.translatable("gui.ecera.gas.biogas")
                : EceraBridgePlatform.fluidLabel(fid);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int machineSlots = OrganicFermenterBlockEntity.TOTAL_SLOTS;
        if (index < machineSlots) {
            if (!moveItemStackTo(stack, machineSlots, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!moveItemStackTo(stack, OrganicFermenterBlockEntity.SLOT_UPGRADE_START, machineSlots, false)
                    && !moveItemStackTo(stack, OrganicFermenterBlockEntity.SLOT_BATTERY, OrganicFermenterBlockEntity.SLOT_BATTERY + 1, false)
                    && !moveItemStackTo(stack, OrganicFermenterBlockEntity.SLOT_FOOD, OrganicFermenterBlockEntity.SLOT_FOOD + 1, false)
                    && !moveItemStackTo(stack, OrganicFermenterBlockEntity.SLOT_CULTURE_IN, OrganicFermenterBlockEntity.SLOT_CULTURE_IN + 1, false)
                    && !moveItemStackTo(stack, OrganicFermenterBlockEntity.SLOT_BIOGAS_IN, OrganicFermenterBlockEntity.SLOT_BIOGAS_IN + 1, false)) {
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
        return new ItemStackHandler(OrganicFermenterBlockEntity.TOTAL_SLOTS) {
            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                return switch (slot) {
                    case OrganicFermenterBlockEntity.SLOT_FOOD ->
                            OrganicFermenterBlockEntity.isAcceptedInput(stack);
                    case OrganicFermenterBlockEntity.SLOT_CULTURE_IN,
                            OrganicFermenterBlockEntity.SLOT_BIOGAS_IN ->
                            FluidUtil.getFluidHandler(EceraBridgePlatform.copyWithCount(stack, 1))
                                    .isPresent();
                    case OrganicFermenterBlockEntity.SLOT_BATTERY ->
                            EceraEnergyHelper.canDischarge(stack, 14);
                    case 7, 8, 9, 10 -> EceraEnergyHelper.isUpgradeItem(stack);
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
