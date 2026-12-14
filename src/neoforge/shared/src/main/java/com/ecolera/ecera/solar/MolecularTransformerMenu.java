package com.ecolera.ecera.solar;

import com.ecolera.ecera.common.solar.MolecularTransformerEngine;
import com.machinera.mhera.gui.DeviceAccessMenu;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Container menu for {@code ecc2:molecular_transformer} with 32-bit safe FE telemetry, resolved
 * output preview sync, and Machinera side-access permissions.
 */
public final class MolecularTransformerMenu extends DeviceAccessMenu {

    private static final int DATA_SLOTS = 21;

    private final Container container;
    private final MolecularTransformerBlockEntity blockEntity;
    private final ContainerData data;

    /** Client constructor invoked via {@code IMenuTypeExtension}. */
    public MolecularTransformerMenu(
            int containerId, Inventory playerInv, RegistryFriendlyByteBuf buf) {
        this(containerId, playerInv, readPosAndUseClientSync(buf));
    }

    private static MolecularTransformerBlockEntity readPosAndUseClientSync(
            RegistryFriendlyByteBuf buf) {
        buf.readBlockPos();
        return null;
    }

    /** Server (or null-backed client) constructor. */
    public MolecularTransformerMenu(
            int containerId, Inventory playerInv, MolecularTransformerBlockEntity blockEntity) {
        super(
                SolarKineticModule.MOLECULAR_TRANSFORMER_MENU.get(),
                containerId,
                playerInv,
                blockEntity);
        this.blockEntity = blockEntity;
        this.container =
                blockEntity != null
                        ? blockEntity
                        : new SimpleContainer(MolecularTransformerBlockEntity.SLOT_COUNT);
        this.data =
                blockEntity != null ? new MtData(blockEntity) : new SimpleContainerData(DATA_SLOTS);

        // Input slot (20, 26) & Output slot (20, 68) matching gui_coordinates.json
        addSlot(new Slot(this.container, MolecularTransformerBlockEntity.SLOT_INPUT, 20, 26));
        addSlot(
                new Slot(this.container, MolecularTransformerBlockEntity.SLOT_OUTPUT, 20, 68) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });

        // Player inventory (30, 111) & hotbar (30, 169)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInv, col + row * 9 + 9, 30 + col * 18, 111 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInv, col, 30 + col * 18, 169));
        }

        addDataSlots(this.data);
        addAccessData();
    }

    /** Intake buffered for the next work tick, excluded from the progress readout. */
    public long pendingFe() {
        return MolecularTransformerEngine.readEnergy(data::get, 12);
    }

    public long totalFe() {
        return MolecularTransformerEngine.readEnergy(data::get, 0);
    }

    public long energyUsed() {
        return MolecularTransformerEngine.readEnergy(data::get, 4);
    }

    public long lastTickPower() {
        return MolecularTransformerEngine.readEnergy(data::get, 8);
    }

    public int progressPercent() {
        return Math.max(0, Math.min(100, data.get(16)));
    }

    public boolean isWorking() {
        return (data.get(17) & 1) != 0;
    }

    public boolean isActive() {
        return (data.get(17) & 2) != 0;
    }

    public boolean isOutputBlocked() {
        return (data.get(17) & 4) != 0;
    }

    public ItemStack inputStack() {
        return container.getItem(MolecularTransformerBlockEntity.SLOT_INPUT);
    }

    public ItemStack resolvedOutputPreview() {
        int rawId = EceraDataSync.combine32(data.get(18), data.get(19));
        int count = data.get(20);
        if (rawId < 0 || count <= 0) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.byId(rawId);
        return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    public int scaledProgress(int barHeight) {
        long total = totalFe();
        long used = energyUsed();
        if (barHeight <= 0 || total <= 0 || used <= 0) {
            return 0;
        }
        return (int) Math.min(barHeight, ((double) used / total) * barHeight);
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
        int invStart = MolecularTransformerBlockEntity.SLOT_COUNT;
        int invEnd = invStart + 27;
        int hotbarEnd = invEnd + 9;

        if (index < invStart) {
            if (!moveItemStackTo(stack, invStart, hotbarEnd, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!moveItemStackTo(
                    stack,
                    MolecularTransformerBlockEntity.SLOT_INPUT,
                    MolecularTransformerBlockEntity.SLOT_INPUT + 1,
                    false)) {
                if (index < invEnd) {
                    if (!moveItemStackTo(stack, invEnd, hotbarEnd, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (!moveItemStackTo(stack, invStart, invEnd, false)) {
                    return ItemStack.EMPTY;
                }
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

    private record MtData(MolecularTransformerBlockEntity entity) implements ContainerData {
        @Override
        public int get(int index) {
            if (index >= 0 && index < 16) return entity.energyWord(index);
            int flags =
                    (entity.isWorking() ? 1 : 0)
                            | (entity.isActive() ? 2 : 0)
                            | (entity.isOutputBlocked() ? 4 : 0);
            int outId = entity.getPendingOutputItemId();
            return switch (index) {
                case 16 -> entity.getProgressPercent();
                case 17 -> flags;
                case 18 -> outId < 0 ? 0xFFFF : EceraDataSync.lo16(outId);
                case 19 -> outId < 0 ? 0xFFFF : EceraDataSync.hi16(outId);
                case 20 -> entity.getPendingOutputCount();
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
