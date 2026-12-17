package com.ecolera.ecera.fusion;

import static com.ecolera.ecera.common.fusion.FusionKind.*;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.common.fusion.FusionKind;
import com.ecolera.ecera.common.fusion.FusionPlant;
import com.machinera.mhera.access.MachinePortCache;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler;

abstract class FusionAdapter extends BlockEntity {

    final FusionKind kind;
    final FusionPlant plant;

    FusionAdapter(BlockPos pos, BlockState state) {
        super(FusionRegistry.TYPE.get(), pos, state);
        kind = ((FusionBlock) state.getBlock()).kind;
        plant = new FusionPlant(kind);
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return new net.minecraft.world.phys.AABB(getBlockPos()).inflate(kind == CORE ? 2 : 0);
    }

    abstract FusionUnit owner();

    private final MachinePortCache energy = new MachinePortCache(this);
    private LazyOptional<IFluidHandler> fluids = LazyOptional.empty();

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (kind != HUB) plant.save(tag::putInt);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (kind != HUB) plant.load(tag::getInt);
    }

    void refresh() {
        fluids.invalidate();
        fluids = LazyOptional.empty();
        energy.invalidate();
    }

    @Override
    public void invalidateCaps() {
        refresh();
        super.invalidateCaps();
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        if (!isRemoved() && kind != CORE) {
            if (cap == ForgeCapabilities.ENERGY && kind == HUB) return energy.energy(side).cast();
            if (cap == ForgeCapabilities.FLUID_HANDLER) {
                if (!fluids.isPresent()) fluids = LazyOptional.of(() -> new Tanks(-1));
                return fluids.cast();
            }
        }
        return super.getCapability(cap, side);
    }

    boolean exchange(Player player, InteractionHand hand, Direction side) {
        return kind != CORE && FluidUtil.interactWithFluidHandler(player, hand, new Tanks(-1));
    }

    ItemStack cursor(ItemStack stack, int index) {
        var view = new Tanks(index);
        var result = FluidUtil.tryEmptyContainer(stack, view, Integer.MAX_VALUE, null, true);
        if (!result.isSuccess())
            result = FluidUtil.tryFillContainer(stack, view, Integer.MAX_VALUE, null, true);
        return result.isSuccess() ? result.getResult() : null;
    }

    private final class Tanks implements IFluidHandler {
        private final int selected;

        Tanks(int tank) {
            selected = tank;
        }

        @Override
        public int getTanks() {
            return 3;
        }

        @Override
        public int getTankCapacity(int i) {
            var o = owner();
            return o == null ? 0 : o.plant.capacity(i);
        }

        @Override
        public FluidStack getFluidInTank(int i) {
            var o = owner();
            if (o == null) return FluidStack.EMPTY;
            return EceraBridgePlatform.fluidStack(
                    FusionPlant.id(o.plant.grade(i)), o.plant.amount(i));
        }

        @Override
        public boolean isFluidValid(int i, FluidStack v) {
            var o = owner();
            return o != null
                    && !v.hasTag()
                    && o.plant.canFill(i, FusionPlant.code(EceraBridgePlatform.fluidId(v)));
        }

        @Override
        public int fill(FluidStack v, FluidAction action) {
            var o = owner();
            if (o == null || v.hasTag() || v.isEmpty()) return 0;
            int n =
                    o.plant.fill(
                            selected,
                            FusionPlant.code(EceraBridgePlatform.fluidId(v)),
                            v.getAmount(),
                            action.simulate());
            if (n > 0 && action.execute()) o.setChanged();
            return n;
        }

        private int output() {
            return selected == -1 ? 2 : selected;
        }

        @Override
        public FluidStack drain(FluidStack v, FluidAction a) {
            if (v.isEmpty() || !v.isFluidEqual(getFluidInTank(output()))) return FluidStack.EMPTY;
            return drain(v.getAmount(), a);
        }

        @Override
        public FluidStack drain(int max, FluidAction a) {
            var o = owner();
            if (o == null) return FluidStack.EMPTY;
            String id = FusionPlant.id(o.plant.grade(output()));
            int n = o.plant.drain(output(), max, a.simulate());
            if (n > 0 && a.execute()) o.setChanged();
            return n <= 0 ? FluidStack.EMPTY : EceraBridgePlatform.fluidStack(id, n);
        }
    }
}
