package com.ecolera.ecera.storage;

import com.ecolera.ecera.bridge.ForgeCompat;
import com.ecolera.ecera.common.giant.GiantCornerPort;
import com.ecolera.ecera.common.storage.StorageKind;
import com.machinera.mhera.access.MachinePortCache;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;

abstract class StorageAdapter extends BlockEntity {
    private final MachinePortCache energy = new MachinePortCache(this);
    private final EnumMap<Direction, LazyOptional<IItemHandler>> items =
            new EnumMap<>(Direction.class);
    private LazyOptional<IFluidHandler> fluid = LazyOptional.empty();

    StorageAdapter(BlockPos pos, BlockState state) {
        super(StorageRegistry.TYPE.get(), pos, state);
    }

    private StorageUnit unit() {
        return (StorageUnit) this;
    }

    static boolean same(ItemStack a, ItemStack b) {
        return ItemStack.isSameItemSameTags(a, b);
    }

    static int identityHash(ItemStack s) {
        return 31 * s.getItem().hashCode() + java.util.Objects.hashCode(s.getTag());
    }

    static int sampleBytes(Level level, ItemStack sample) {
        // Forge 1.19 has no Tag.sizeInBytes(). Count once without allocating a byte buffer.
        try (var out = new java.io.DataOutputStream(java.io.OutputStream.nullOutputStream())) {
            sample.save(new CompoundTag()).write(out);
            return out.size();
        } catch (java.io.IOException invalid) {
            return -1;
        }
    }

    static int handlerSlots(Level level, ItemStack sample, BlockEntity block) {
        var cap = ForgeCapabilities.ITEM_HANDLER;
        var handler = sample.getCapability(cap).resolve().orElse(null);
        if (handler != null && handler.getSlots() > 0) return handler.getSlots();
        if (block == null) return 0;
        var view = block.getCapability(cap).resolve().orElse(null);
        if (view != null && view.getSlots() > 0) return view.getSlots();
        int slots = 0;
        for (var side : Direction.values()) {
            var sided = block.getCapability(cap, side).resolve().orElse(null);
            if (sided != null) slots = Math.max(slots, sided.getSlots());
        }
        return slots;
    }

    static void message(Player player, Component text) {
        player.displayClientMessage(text, true);
    }

    int fluidId() {
        var tank = unit().tank;
        return tank == null || tank.key() == null
                ? 0
                : ForgeCompat.fluidRegistryId(tank.key().fluid());
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return new net.minecraft.world.phys.AABB(getBlockPos()).inflate(1, 1, 1).move(0, 1, 0);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return unit().visualTag();
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        unit().visibleFluid = tag.getInt("Fluid");
        unit().visibleAmount = tag.getInt("Volume");
        unit().visibleOccupied = tag.getBoolean("Occupied");
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet) {
        if (packet.getTag() != null) handleUpdateTag(packet.getTag());
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        var u = unit();
        if (u.fe > 0) tag.putInt("Fe", u.fe);
        if (u.hub != null)
            u.hub.save(
                    tag::putInt,
                    tag::putLong,
                    tag::putIntArray,
                    (key, cells) ->
                            tag.put(key, ContainerHelper.saveAllItems(new CompoundTag(), cells)));
        if (u.ledger != null)
            u.ledger.save(
                    tag::putInt,
                    tag::putIntArray,
                    (key, items) ->
                            tag.put(key, ContainerHelper.saveAllItems(new CompoundTag(), items)));
        if (u.tank != null && u.tank.amount() > 0)
            tag.put("Tank", u.tank.key().stack(u.tank.amount()).writeToNBT(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        var u = unit();
        u.fe = Math.max(0, Math.min(StorageKind.BUFFER_FE, tag.getInt("Fe")));
        if (u.kind == StorageKind.HUB && tag.contains("HubRows"))
            u.hub =
                    HubInventory.load(
                            tag.getInt("HubRows"),
                            tag.getInt("HubPorts"),
                            tag.getLong("HubFe"),
                            (key, n) -> Arrays.copyOf(tag.getIntArray(key), n),
                            (key, cells) ->
                                    ContainerHelper.loadAllItems(tag.getCompound(key), cells));
        if (u.kind == StorageKind.ITEMS && (tag.contains("Modules") || tag.contains("PortModes")))
            u.ledger =
                    ItemLedger.load(
                            (key, fallback) -> tag.getInt(key),
                            (key, n) -> Arrays.copyOf(tag.getIntArray(key), n),
                            (key, items) ->
                                    ContainerHelper.loadAllItems(tag.getCompound(key), items));
        if (u.kind.tank() && tag.contains("Tank")) {
            u.prepare();
            var stack = FluidStack.loadFluidStackFromNBT(tag.getCompound("Tank"));
            if (!stack.isEmpty()) u.tank.restore(FluidIdentity.of(stack), stack.getAmount());
        }
    }

    void refreshPorts() {
        var previous = List.copyOf(items.values());
        items.clear();
        previous.forEach(LazyOptional::invalidate);
        energy.invalidate();
        fluid.invalidate();
        fluid = LazyOptional.empty();
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        refreshPorts();
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        if (getBlockState().getValue(StorageBlock.PART) != 0) {
            if (cap == ForgeCapabilities.ENERGY
                    && !unit().kind.tank()
                    && (unit().kind != StorageKind.HUB
                            || EnergyHubUnit.connects(getBlockState(), side)))
                return energy.energy(side).cast();
            if (cap == ForgeCapabilities.ITEM_HANDLER) {
                var port = unit().connectedPort(side);
                if (port == null) return LazyOptional.empty();
                return items.computeIfAbsent(
                                side,
                                face -> LazyOptional.of(() -> new GoodsHandler(unit(), face, port)))
                        .cast();
            }
            if (cap == ForgeCapabilities.FLUID_HANDLER && unit().kind.tank()) {
                if (!fluid.isPresent()) fluid = LazyOptional.of(TankPort::new);
                return fluid.cast();
            }
        }
        return super.getCapability(cap, side);
    }

    private static final class GoodsHandler extends ItemPort implements IItemHandler {
        GoodsHandler(StorageUnit unit, Direction side, GiantCornerPort port) {
            super(unit, side, port);
        }
    }

    boolean exchange(Player player, InteractionHand hand, Direction side) {
        return FluidUtil.interactWithFluidHandler(player, hand, new TankPort());
    }

    ItemStack exchangeCursor(ItemStack stack) {
        var result =
                FluidUtil.tryEmptyContainer(stack, new TankPort(), Integer.MAX_VALUE, null, true);
        if (!result.isSuccess())
            result =
                    FluidUtil.tryFillContainer(
                            stack, new TankPort(), Integer.MAX_VALUE, null, true);
        return result.isSuccess() ? result.getResult() : null;
    }

    private final class TankPort implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int slot) {
            var c = unit().core();
            return c == null || slot != 0 || c.tank.key() == null
                    ? FluidStack.EMPTY
                    : c.tank.key().stack(c.tank.amount());
        }

        @Override
        public int getTankCapacity(int slot) {
            return slot == 0 ? unit().volume() : 0;
        }

        @Override
        public boolean isFluidValid(int slot, FluidStack stack) {
            var c = unit().core();
            return c != null
                    && slot == 0
                    && !stack.isEmpty()
                    && c.tank.accepts(FluidIdentity.of(stack));
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            var c = unit().core();
            if (c == null || resource.isEmpty()) return 0;
            int moved =
                    c.tank.fill(
                            FluidIdentity.of(resource), resource.getAmount(), action.simulate());
            if (action.execute() && moved > 0) c.setChanged();
            return moved;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return resource.isEmpty() || !resource.isFluidEqual(getFluidInTank(0))
                    ? FluidStack.EMPTY
                    : drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int max, FluidAction action) {
            var c = unit().core();
            if (c == null) return FluidStack.EMPTY;
            var key = c.tank.key();
            int moved = c.tank.drain(key, max, action.simulate());
            if (action.execute() && moved > 0) c.setChanged();
            return moved == 0 ? FluidStack.EMPTY : key.stack(moved);
        }
    }
}
