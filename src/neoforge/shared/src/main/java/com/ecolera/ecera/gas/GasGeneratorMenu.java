package com.ecolera.ecera.gas;

import com.ecolera.ecera.common.gas.GasFuelDefinition;
import com.ecolera.ecera.common.gas.GasFuelRegistry;
import com.ecolera.ecera.common.gas.GasFuelSpec;
import com.ecolera.ecera.common.gas.GasGeneratorEngine;
import com.ecolera.ecera.giant.GiantGasModule;
import com.ecolera.ecera.giant.GiantGasPlatform;
import com.machinera.mhera.power.FeItems;
import com.machinera.mhera.gui.DeviceAccessMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Container menu for {@code ecc2:gas_generator} aligned to {@code gas_generator.png}. */
public final class GasGeneratorMenu extends DeviceAccessMenu {

    // 0: gasMb, 1: storedFe, 2: fuelOrdinal+1 (legacy), 3: generatingFePerTick, 4: active,
    // 5: fluidRegistryId, 6: tankCapacityMb, 7: bufferCapacity, 8: outputTier
    private static final int DATA_COUNT = 9;

    private final Container container;
    private final ContainerData data;

    public GasGeneratorMenu(int containerId, Inventory playerInventory, GasGeneratorBlockEntity be) {
        this(containerId, playerInventory, be, be, createData(be));
    }

    public static GasGeneratorMenu fromNetwork(
            int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        buf.readBlockPos();
        SimpleContainer clientContainer =
                new SimpleContainer(GasGeneratorBlockEntity.INVENTORY_SIZE) {
                    @Override
                    public boolean canPlaceItem(int slot, ItemStack stack) {
                        return switch (slot) {
                            case GasGeneratorBlockEntity.SLOT_GAS_CELL_IN ->
                                    GiantGasPlatform.isDrainableContainer(
                                            stack, GiantGasPlatform::isGasFuel);
                            case GasGeneratorBlockEntity.SLOT_IO -> GasGeneratorBlockEntity.isIoUpgrade(stack);
                    case GasGeneratorBlockEntity.SLOT_CHARGE ->
                                    FeItems.canCharge(stack);
                            default -> false;
                        };
                    }
                };
        return new GasGeneratorMenu(
                containerId,
                playerInventory,
                null,
                clientContainer,
                new SimpleContainerData(DATA_COUNT));
    }

    private GasGeneratorMenu(
            int containerId,
            Inventory playerInventory,
            GasGeneratorBlockEntity device,
            Container container,
            ContainerData data) {
        super(GiantGasModule.GAS_GENERATOR_MENU.get(), containerId, playerInventory, device);
        this.container = container;
        this.data = data;

        // 0..1: gas cell in (45, 21) & out (45, 57)
        addSlot(
                new Slot(container, GasGeneratorBlockEntity.SLOT_GAS_CELL_IN, 45, 21) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return container.canPlaceItem(
                                GasGeneratorBlockEntity.SLOT_GAS_CELL_IN, stack);
                    }
                });
        addSlot(
                new Slot(container, GasGeneratorBlockEntity.SLOT_GAS_CELL_OUT, 45, 57) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
        // 2: charge slot (135, 23)
        addSlot(
                new Slot(container, GasGeneratorBlockEntity.SLOT_CHARGE, 135, 23) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return container.canPlaceItem(GasGeneratorBlockEntity.SLOT_CHARGE, stack);
                    }
                });

        addSlot(new Slot(container, GasGeneratorBlockEntity.SLOT_IO, 156, 23) {
            @Override public boolean mayPlace(ItemStack stack) { return GasGeneratorBlockEntity.isIoUpgrade(stack); }
            @Override public int getMaxStackSize() { return 4; }
        });

        // Player inventory (8, 84) & hotbar (8, 142)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(playerInventory, c + r * 9 + 9, 8 + c * 18, 84 + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(new Slot(playerInventory, c, 8 + c * 18, 142));
        }

        addDataSlots(data);
        addAccessData();
    }

    private static ContainerData createData(GasGeneratorBlockEntity be) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> be.gasMb();
                    case 1 -> (int) Math.round(be.storedFe());
                    case 2 -> be.currentFuel() == null ? 0 : be.currentFuel().ordinal() + 1;
                    case 3 -> (int) Math.round(be.generatingFePerTick());
                    case 4 -> be.isMachineActive() ? 1 : 0;
                    case 5 -> GiantGasPlatform.fluidRegistryId(be.storedFluidId());
                    case 6 -> be.tankCapacityMb();
                    case 7 -> (int) Math.min(Integer.MAX_VALUE, Math.round(be.bufferCapacity()));
                    case 8 -> be.outputTier();
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int machineSlots = GasGeneratorBlockEntity.INVENTORY_SIZE;
        if (index < machineSlots) {
            if (!moveItemStackTo(stack, machineSlots, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (GasGeneratorBlockEntity.isIoUpgrade(stack)) {
                moveItemStackTo(stack, GasGeneratorBlockEntity.SLOT_IO, machineSlots, false);
            } else if (GiantGasPlatform.isDrainableContainer(
                    stack, GiantGasPlatform::isGasFuel)) {
                moveItemStackTo(stack, 0, 1, false);
            } else if (container.canPlaceItem(GasGeneratorBlockEntity.SLOT_CHARGE, stack)) {
                moveItemStackTo(stack, 2, 3, false);
            }
            if (stack.getCount() == copy.getCount()) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return copy;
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

    public int gasMb() {
        return Math.max(0, Math.min(tankCapacityMb(), data.get(0)));
    }

    public int storedFe() {
        return Math.max(0, Math.min(bufferCapacity(), data.get(1)));
    }

    public GasFuelSpec currentFuel() {
        int code = data.get(2);
        GasFuelSpec[] all = GasFuelSpec.values();
        return code >= 1 && code <= all.length ? all[code - 1] : null;
    }

    public int storedFluidRegistryId() {
        int id = data.get(5);
        if (id > 0) {
            return id;
        }
        GasFuelSpec legacy = currentFuel();
        return legacy != null ? GiantGasPlatform.fluidRegistryId(legacy.fluidId()) : 0;
    }

    public String storedFluidId() {
        String fid = GiantGasPlatform.fluidIdByRegistryId(storedFluidRegistryId());
        if (!fid.isEmpty()) {
            return fid;
        }
        GasFuelSpec legacy = currentFuel();
        return legacy != null ? legacy.fluidId() : "";
    }

    public Component storedFluidDisplayName() {
        String fid = storedFluidId();
        if (fid.isEmpty()) {
            return Component.translatable("gui.ecera.gas.empty");
        }
        GasFuelDefinition def = GasFuelRegistry.DEFAULT.byFluidId(fid).orElse(null);
        return GiantGasPlatform.fuelDisplayName(def, fid);
    }

    public int generatingFePerTick() {
        return Math.max(0, data.get(3));
    }

    public boolean isMachineActive() {
        return data.get(4) != 0;
    }
}
