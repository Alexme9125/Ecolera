package com.ecolera.ecera.fusion;

import static com.ecolera.ecera.common.fusion.FusionKind.*;

import com.ecolera.ecera.common.fusion.FusionKind;
import com.ecolera.ecera.common.fusion.FusionPlant;
import com.ecolera.ecera.giant.*;
import com.ecolera.ecera.solar.EceraSaveBlockEntity;
import com.ecolera.ecera.solar.EceraTagIO;
import com.machinera.mhera.access.ProcessingSlots;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

abstract class FusionAdapter extends EceraSaveBlockEntity implements EceraCapabilityProvider {

    final FusionKind kind;
    final FusionPlant plant;

    FusionAdapter(BlockPos pos, BlockState state) {
        super(FusionRegistry.TYPE.get(), pos, state);
        kind = ((FusionBlock) state.getBlock()).kind;
        plant = new FusionPlant(kind);
    }

    abstract FusionUnit owner();

    @Override
    protected void saveEcera(EceraTagIO.Writer out) {
        if (kind != HUB) plant.save(out::putInt);
    }

    @Override
    protected void loadEcera(EceraTagIO.Reader in) {
        if (kind != HUB) plant.load(key -> in.getInt(key, 0));
    }

    void refresh() {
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
        return kind == CORE ? null : new Tanks();
    }

    boolean exchange(Player player, InteractionHand hand, Direction side) {
        return kind != CORE
                && GiantGasPlatform.interactPlayerFluid(this, player, hand, side, new Tanks());
    }

    ItemStack cursor(ItemStack stack, int index) {
        var unit = owner();
        if (unit == null) return null;
        var p = unit.plant;
        var incoming =
                GiantGasPlatform.drainFluidContainer(
                        stack,
                        id -> p.canFill(index, FusionPlant.code(id)),
                        p.capacity(index) - p.amount(index));
        if (incoming != null) {
            int amount = incoming.amountMb();
            if (p.fill(index, FusionPlant.code(incoming.fluidId()), amount, true) != amount)
                return null;
            p.fill(index, FusionPlant.code(incoming.fluidId()), amount, false);
            unit.setChanged();
            return incoming.resultingItem();
        }
        if (p.amount(index) == 0) return null;
        var result =
                GiantGasPlatform.fillFluidContainer(
                        stack, FusionPlant.id(p.grade(index)), p.amount(index));
        if (result == null) return null;
        p.drain(index, result.amountMb(), false);
        unit.setChanged();
        return result.resultingItem();
    }

    private final class Tanks implements EceraFluidTankView {
        @Override
        public int tankCount() {
            return 3;
        }

        @Override
        public int tankCapacity(int i) {
            var o = owner();
            return o == null ? 0 : o.plant.capacity(i);
        }

        @Override
        public String fluidId(int i) {
            var o = owner();
            return o == null ? "" : FusionPlant.id(o.plant.grade(i));
        }

        @Override
        public int fluidAmount(int i) {
            var o = owner();
            return o == null ? 0 : o.plant.amount(i);
        }

        @Override
        public boolean acceptsFluid(int i, String id) {
            var o = owner();
            return o != null && o.plant.canFill(i, FusionPlant.code(id));
        }

        @Override
        public boolean allowsInput() {
            return owner() != null;
        }

        @Override
        public boolean allowsOutput() {
            return owner() != null;
        }

        @Override
        public String defaultDrainFluidId() {
            return fluidId(2);
        }

        @Override
        public int fillFluid(int i, String id, int amount, boolean simulate) {
            var o = owner();
            return o == null ? 0 : o.plant.fill(i, FusionPlant.code(id), amount, simulate);
        }

        @Override
        public int drainFluid(int i, String id, int limit, boolean simulate) {
            var o = owner();
            if (o == null || i != -1 && i != 2 || !id.isEmpty() && !id.equals(fluidId(2))) return 0;
            return o.plant.drain(2, limit, simulate);
        }

        @Override
        public void restoreSnapshot(Snapshot s) {
            var o = owner();
            if (o == null) return;
            for (int i = 0; i < 3; i++)
                o.plant.restoreTank(i, FusionPlant.code(s.fluidIds()[i]), s.amounts()[i]);
        }

        @Override
        public void markChanged() {
            var o = owner();
            if (o != null) o.setChanged();
        }
    }
}
