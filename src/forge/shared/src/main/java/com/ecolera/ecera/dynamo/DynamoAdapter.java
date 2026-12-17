package com.ecolera.ecera.dynamo;

import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.common.kinetic.KineticDynamo;
import com.machinera.mhera.access.MachinePortCache;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;

import java.util.function.Consumer;

abstract class DynamoAdapter extends BlockEntity implements EceraTelemetryProvider {
    final KineticDynamo dynamo;

    DynamoAdapter(BlockPos pos, BlockState state) {
        super(DynamoRegistry.TYPE.get(), pos, state);
        dynamo = new KineticDynamo(((DynamoBlock) state.getBlock()).tier);
    }

    private final MachinePortCache ports = new MachinePortCache(this);

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("fe", dynamo.stored());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        dynamo.restore(tag.getLong("fe"));
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        if (cap == ForgeCapabilities.ENERGY && !isRemoved()) return ports.energy(side).cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        ports.invalidate();
        super.invalidateCaps();
    }

    @Override
    public void appendEceraClientTelemetry(
            CompoundTag tag, Direction face, Consumer<Component> out) {
        out.accept(
                Component.translatable(
                        "gui.ecera.dynamo.flow", tag.getInt("InputKu"), tag.getInt("OutputFe")));
        out.accept(
                Component.literal(
                        tag.getInt("StoredFe")
                                + " / "
                                + ((DynamoBlock) getBlockState().getBlock()).tier.capacity
                                + " FE"));
    }
}
