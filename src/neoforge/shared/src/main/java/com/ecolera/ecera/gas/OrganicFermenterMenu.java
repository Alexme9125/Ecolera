package com.ecolera.ecera.gas;

import com.ecolera.ecera.api.EceraTelemetryFormat;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.GasProcessMachine;
import com.ecolera.ecera.common.gas.OrganicFermenterEngine;
import com.ecolera.ecera.giant.EceraSyncData;
import com.ecolera.ecera.giant.EceraUpgradeHelper;
import com.ecolera.ecera.giant.GiantGasModule;
import com.ecolera.ecera.giant.GiantGasPlatform;
import com.machinera.mhera.power.EuItems;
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

/** Container menu for {@code ecc2:organic_fermenter} aligned to {@code organic_fermenter.png}. */
public final class OrganicFermenterMenu extends DeviceAccessMenu {

    // 0: progress (0..1000), 1..2: storedEU, 3..4: maxEU, 5: cultureMb, 6: biogasMb,
    // 7: inputFluidRegistryId, 8: outputFluidRegistryId
    private static final int DATA_COUNT = 9;

    private final Container container;
    private final ContainerData data;

    public OrganicFermenterMenu(
            int containerId, Inventory playerInventory, OrganicFermenterBlockEntity be) {
        this(containerId, playerInventory, be, be, createData(be));
    }

    public static OrganicFermenterMenu fromNetwork(
            int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        buf.readBlockPos();
        SimpleContainer clientContainer =
                new SimpleContainer(OrganicFermenterBlockEntity.INVENTORY_SIZE) {
                    @Override
                    public boolean canPlaceItem(int slot, ItemStack stack) {
                        return switch (slot) {
                            case OrganicFermenterBlockEntity.SLOT_FOOD_INPUT ->
                                    OrganicFermenterBlockEntity.isAcceptedInput(stack);
                            case OrganicFermenterBlockEntity.SLOT_CULTURE_CELL_IN ->
                                    GiantGasPlatform.isDrainableContainer(
                                            stack, OrganicFermenterBlockEntity::isAcceptedInputFluid);
                            case OrganicFermenterBlockEntity.SLOT_BIOGAS_CELL_IN ->
                                    GiantGasPlatform.isFillableProcessOutputContainer(
                                            stack, GasProcessMachine.ORGANIC_FERMENTER, "");
                            case OrganicFermenterBlockEntity.SLOT_BATTERY ->
                                    EuItems.canDischarge(stack, 14)
                                            || GiantGasPlatform.isRedstoneDust(stack);
                            case 7, 8, 9, 10 ->
                                    EceraUpgradeHelper.isAcceptedUpgrade(stack, true, true);
                            default -> false;
                        };
                    }
                };
        return new OrganicFermenterMenu(
                containerId,
                playerInventory,
                null,
                clientContainer,
                new SimpleContainerData(DATA_COUNT));
    }

    private OrganicFermenterMenu(
            int containerId,
            Inventory playerInventory,
            OrganicFermenterBlockEntity device,
            Container container,
            ContainerData data) {
        super(GiantGasModule.ORGANIC_FERMENTER_MENU.get(), containerId, playerInventory, device);
        this.container = container;
        this.data = data;

        // 0: food input (61, 21), 1: container return (83, 21)
        addSlot(filteredSlot(container, OrganicFermenterBlockEntity.SLOT_FOOD_INPUT, 61, 21));
        addSlot(outputSlot(container, OrganicFermenterBlockEntity.SLOT_CONTAINER_RETURN, 83, 21));
        // 2..3: culture cell in (37, 21) & out (37, 57)
        addSlot(filteredSlot(container, OrganicFermenterBlockEntity.SLOT_CULTURE_CELL_IN, 37, 21));
        addSlot(outputSlot(container, OrganicFermenterBlockEntity.SLOT_CULTURE_CELL_OUT, 37, 57));
        // 4..5: biogas cell in (131, 21) & out (131, 57)
        addSlot(filteredSlot(container, OrganicFermenterBlockEntity.SLOT_BIOGAS_CELL_IN, 131, 21));
        addSlot(outputSlot(container, OrganicFermenterBlockEntity.SLOT_BIOGAS_CELL_OUT, 131, 57));
        // 6: battery (83, 64)
        addSlot(filteredSlot(container, OrganicFermenterBlockEntity.SLOT_BATTERY, 83, 64));
        // 7..10: upgrades (153, 19/37/55/73)
        for (int i = 0; i < OrganicFermenterBlockEntity.UPGRADE_COUNT; i++) {
            addSlot(
                    filteredSlot(
                            container,
                            OrganicFermenterBlockEntity.UPGRADE_START + i,
                            153,
                            19 + i * 18));
        }

        // Player inventory (8, 98) & hotbar (8, 156)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(playerInventory, c + r * 9 + 9, 8 + c * 18, 98 + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(new Slot(playerInventory, c, 8 + c * 18, 156));
        }

        addDataSlots(data);
        addAccessData();
    }

    private static ContainerData createData(OrganicFermenterBlockEntity be) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                int eu = (int) Math.min(Integer.MAX_VALUE, Math.round(be.storedEu()));
                int cap = (int) Math.min(Integer.MAX_VALUE, Math.round(be.energyCapacity()));
                return switch (index) {
                    case 0 -> be.engine().scaledProgress(1000);
                    case 1 -> EceraSyncData.low16(eu);
                    case 2 -> EceraSyncData.high16(eu);
                    case 3 -> EceraSyncData.low16(cap);
                    case 4 -> EceraSyncData.high16(cap);
                    case 5 -> be.cultureMb();
                    case 6 -> be.biogasMb();
                    case 7 -> GiantGasPlatform.fluidRegistryId(be.inputFluidId());
                    case 8 -> GiantGasPlatform.fluidRegistryId(be.outputFluidId());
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
        int machineSlots = OrganicFermenterBlockEntity.INVENTORY_SIZE;
        if (index < machineSlots) {
            if (!moveItemStackTo(stack, machineSlots, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (EceraUpgradeHelper.isAcceptedUpgrade(stack, true, true)) {
                moveItemStackTo(stack, 7, 11, false);
            } else if (OrganicFermenterBlockEntity.isAcceptedInput(stack)) {
                moveItemStackTo(stack, 0, 1, false);
            } else if (GiantGasPlatform.isDrainableContainer(
                    stack, OrganicFermenterBlockEntity::isAcceptedInputFluid)) {
                moveItemStackTo(stack, 2, 3, false);
            } else if (GiantGasPlatform.isFillableProcessOutputContainer(
                    stack, GasProcessMachine.ORGANIC_FERMENTER, outputFluidId())) {
                moveItemStackTo(stack, 4, 5, false);
            } else if (container.canPlaceItem(OrganicFermenterBlockEntity.SLOT_BATTERY, stack)) {
                moveItemStackTo(stack, 6, 7, false);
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

    public int progressPermille() {
        return Math.max(0, Math.min(1000, data.get(0)));
    }

    public int storedEu() {
        return EceraSyncData.unpack32(data.get(1), data.get(2));
    }

    public int energyCapacity() {
        return Math.max(1, EceraSyncData.unpack32(data.get(3), data.get(4)));
    }

    public int cultureMb() {
        return Math.max(0, Math.min(OrganicFermenterEngine.CULTURE_TANK_CAPACITY_MB, data.get(5)));
    }

    public int biogasMb() {
        return Math.max(0, Math.min(OrganicFermenterEngine.BIOGAS_TANK_CAPACITY_MB, data.get(6)));
    }

    public int inputFluidRegistryId() {
        int id = data.get(7);
        return id > 0 ? id : GiantGasPlatform.fluidRegistryId(EceraIds.CULTURE_MEDIUM_ID);
    }

    public String inputFluidId() {
        return GiantGasPlatform.fluidIdByRegistryId(data.get(7));
    }

    public Component inputFluidDisplayName() {
        String fid = inputFluidId();
        return fid.isEmpty()
                ? Component.translatable("gui.ecera.gas.culture_medium")
                : EceraTelemetryFormat.fluidLabel(fid);
    }

    public int outputFluidRegistryId() {
        int id = data.get(8);
        return id > 0 ? id : GiantGasPlatform.fluidRegistryId(EceraIds.MHERA_BIOGAS_ID);
    }

    public String outputFluidId() {
        return GiantGasPlatform.fluidIdByRegistryId(data.get(8));
    }

    public Component outputFluidDisplayName() {
        String fid = outputFluidId();
        return fid.isEmpty()
                ? Component.translatable("gui.ecera.gas.biogas")
                : EceraTelemetryFormat.fluidLabel(fid);
    }

    private Slot filteredSlot(Container inv, int slot, int x, int y) {
        return new Slot(inv, slot, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return inv.canPlaceItem(slot, stack);
            }
        };
    }

    private Slot outputSlot(Container inv, int slot, int x, int y) {
        return new Slot(inv, slot, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        };
    }
}
