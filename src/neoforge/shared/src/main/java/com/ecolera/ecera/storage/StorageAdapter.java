package com.ecolera.ecera.storage;

import com.ecolera.ecera.common.storage.StorageKind;
import com.ecolera.ecera.giant.EceraCapabilityProvider;
import com.ecolera.ecera.giant.EceraDataReader;
import com.ecolera.ecera.giant.EceraDataWriter;
import com.ecolera.ecera.giant.EceraFluidTankView;
import com.ecolera.ecera.giant.GiantGasPlatform;
import com.machinera.mhera.access.ProcessingSlots;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

abstract class StorageAdapter extends StorageSync implements EceraCapabilityProvider {
    StorageAdapter(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    private StorageUnit unit() {
        return (StorageUnit) this;
    }

    static void message(Player player, Component text) {
        GiantGasPlatform.sendActionBar(player, text);
    }

    static boolean same(ItemStack a, ItemStack b) {
        return ItemStack.isSameItemSameComponents(a, b);
    }

    static int identityHash(ItemStack stack) {
        return ItemStack.hashItemAndComponents(stack);
    }

    static int sampleBytes(Level level, ItemStack sample) {
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        return ItemStack.CODEC
                .encodeStart(ops, sample)
                .result()
                .map(tag -> tag.sizeInBytes())
                .orElse(-1);
    }

    @Override
    protected void onRemovedFromWorld(ServerLevel level, BlockPos pos, BlockState old) {
        StorageStructure.dissolve(level, unit(), true);
    }

    @Override
    protected void saveState(EceraDataWriter out) {
        var u = unit();
        if (u.fe > 0) out.putInt("Fe", u.fe);
        if (u.hub != null) u.hub.save(out::putInt, out::putLong, out::putIntArray, out::putItems);
        if (u.ledger != null) u.ledger.save(out::putInt, out::putIntArray, out::putItems);
        if (u.tank != null && u.tank.amount() > 0) {
            out.putString("FluidId", u.tank.key().id());
            out.putInt("Amount", u.tank.amount());
            if (!u.tank.key().components().isEmpty())
                out.putFluidComponents("FluidData", u.tank.key().components());
        }
    }

    @Override
    protected void loadState(EceraDataReader in) {
        var u = unit();
        u.fe = Math.max(0, Math.min(StorageKind.BUFFER_FE, in.getInt("Fe", 0)));
        if (u.kind == StorageKind.HUB && in.getInt("HubRows", -1) >= 0)
            u.hub =
                    HubInventory.load(
                            in.getInt("HubRows", 0),
                            in.getInt("HubPorts", 0),
                            in.getLong("HubFe", 0),
                            in::getIntArray,
                            in::loadItems);
        if (u.kind == StorageKind.ITEMS
                && (in.getInt("Modules", 0) > 0 || in.getInt("PortModes", -1) >= 0))
            u.ledger = ItemLedger.load(in::getInt, in::getIntArray, in::loadItems);
        if (u.kind.tank() && in.getInt("Amount", 0) > 0) {
            u.prepare();
            String id = in.getString("FluidId", "");
            if (!id.isEmpty())
                u.tank.restore(
                        new FluidIdentity(id, in.fluidComponents("FluidData")),
                        in.getInt("Amount", 0));
        }
    }

    int fluidId() {
        var tank = unit().tank;
        return tank == null || tank.key() == null
                ? 0
                : GiantGasPlatform.fluidRegistryId(tank.key().id());
    }

    void refreshPorts() {
        invalidateCapabilities();
    }

    @Override
    public boolean usesMachineAccess() {
        return false;
    }

    @Override
    public ProcessingSlots itemCapabilitySlots(Direction side) {
        return null;
    }

    @Override
    public EceraFluidTankView fluidCapabilityTank(Direction side) {
        return unit().kind.tank() && getBlockState().getValue(StorageBlock.PART) != 0
                ? new TankPort()
                : null;
    }

    boolean exchange(Player player, InteractionHand hand, Direction side) {
        return GiantGasPlatform.interactPlayerFluid(this, player, hand, side, new TankPort());
    }

    ItemStack exchangeCursor(ItemStack stack) {
        var tank = unit().tank;
        if (tank.key() != null && !tank.key().components().isEmpty()) return null;
        var incoming =
                GiantGasPlatform.drainFluidContainer(
                        stack,
                        id -> tank.key() == null || tank.key().id().equals(id),
                        tank.capacity() - tank.amount());
        if (incoming != null) {
            tank.fill(
                    new FluidIdentity(incoming.fluidId(), DataComponentPatch.EMPTY),
                    incoming.amountMb(),
                    false);
            setChanged();
            return incoming.resultingItem();
        }
        if (tank.key() == null) return null;
        var outgoing = GiantGasPlatform.fillFluidContainer(stack, tank.key().id(), tank.amount());
        if (outgoing == null) return null;
        tank.drain(tank.key(), outgoing.amountMb(), false);
        setChanged();
        return outgoing.resultingItem();
    }

    private final class TankPort implements EceraFluidTankView {
        @Override
        public int tankCount() {
            return 1;
        }

        @Override
        public int tankCapacity(int slot) {
            return unit().volume();
        }

        @Override
        public boolean allowsInput() {
            return unit().core() != null;
        }

        @Override
        public boolean allowsOutput() {
            return allowsInput();
        }

        @Override
        public int fluidAmount(int slot) {
            var c = unit().core();
            return c == null ? 0 : c.tank.amount();
        }

        @Override
        public String fluidId(int slot) {
            var c = unit().core();
            return c == null || c.tank.key() == null ? "" : c.tank.key().id();
        }

        @Override
        public DataComponentPatch components(int slot) {
            var c = unit().core();
            return c == null || c.tank.key() == null
                    ? DataComponentPatch.EMPTY
                    : c.tank.key().components();
        }

        @Override
        public boolean acceptsFluid(int slot, String id) {
            return acceptsFluid(slot, id, DataComponentPatch.EMPTY);
        }

        @Override
        public boolean acceptsFluid(int slot, String id, DataComponentPatch patch) {
            var c = unit().core();
            return c != null
                    && (slot == 0 || slot == -1)
                    && !id.isEmpty()
                    && c.tank.accepts(new FluidIdentity(id, patch));
        }

        @Override
        public int fillFluid(int slot, String id, int amount, boolean simulate) {
            return fillFluid(slot, id, DataComponentPatch.EMPTY, amount, simulate);
        }

        @Override
        public int fillFluid(
                int slot, String id, DataComponentPatch patch, int amount, boolean simulate) {
            if (!acceptsFluid(slot, id, patch)) return 0;
            return unit().core().tank.fill(new FluidIdentity(id, patch), amount, simulate);
        }

        @Override
        public int drainFluid(int slot, String id, int amount, boolean simulate) {
            var c = unit().core();
            if (c == null
                    || (slot != 0 && slot != -1)
                    || (!id.isEmpty() && !id.equals(fluidId(slot)))) return 0;
            return c.tank.drain(c.tank.key(), amount, simulate);
        }

        @Override
        public void restoreSnapshot(Snapshot snapshot) {
            var c = unit().core();
            if (c != null)
                c.tank.restore(
                        new FluidIdentity(snapshot.fluidIds()[0], snapshot.components(0)),
                        snapshot.amounts()[0]);
        }

        @Override
        public void markChanged() {
            var c = unit().core();
            if (c != null) c.setChanged();
        }
    }
}
