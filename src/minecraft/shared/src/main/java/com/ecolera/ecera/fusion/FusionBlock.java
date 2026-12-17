package com.ecolera.ecera.fusion;

import static com.ecolera.ecera.common.fusion.FusionKind.*;

import com.ecolera.ecera.bridge.EceraPowerConnectable;
import com.ecolera.ecera.common.fusion.FusionKind;
import com.machinera.mhera.wrench.WrenchTarget;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** An operational block. Inert frame and glass parts use plain blocks without ticking entities. */
public final class FusionBlock extends FusionBlockBase
        implements EntityBlock, EceraPowerConnectable, WrenchTarget {
    static final IntegerProperty PHASE = IntegerProperty.create("phase", 0, 3);
    final FusionKind kind;

    static Block create(Properties p, FusionKind k) {
        if (!k.machine()) return new Wall(k == SHELL ? p.noOcclusion() : p, k);
        return new FusionBlock(p, k);
    }

    static final class Wall extends Block {
        final FusionKind kind;

        @Override
        public boolean skipRendering(BlockState state, BlockState adjacent, Direction direction) {
            return kind == SHELL && adjacent.is(this)
                    || super.skipRendering(state, adjacent, direction);
        }

        Wall(Properties p, FusionKind kind) {
            super(p);
            this.kind = kind;
        }
    }

    private FusionBlock(Properties p, FusionKind kind) {
        super(
                p.lightLevel(
                        state ->
                                state.getValue(PHASE) == 2
                                        ? 14
                                        : state.getValue(PHASE) == 1 ? 9 : 0));
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(PHASE, 0));
    }

    /** Localized specification or the core's dedication. */
    public MutableComponent specification() {
        return Component.translatable("tooltip.ecera." + kind.path);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(PHASE);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FusionUnit(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (!(level instanceof ServerLevel server)
                || type != FusionRegistry.TYPE.get()
                || kind == HUB && state.getValue(PHASE) == 0) return null;
        return (world, pos, st, entity) -> ((FusionUnit) entity).tick(server);
    }

    @Override
    public boolean eceraAcceptsCable(BlockState state, Direction face) {
        return kind == HUB;
    }

    @Override
    protected boolean onUseBlock(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            Direction side) {
        if (player.isShiftKeyDown() && !player.getItemInHand(hand).isEmpty()) return false;
        if (!(player instanceof ServerPlayer sp)
                || !(level.getBlockEntity(pos) instanceof FusionUnit u)) return true;
        FusionUnit owner = u.owner();
        if (owner == null) {
            sp.sendSystemMessage(Component.translatable("gui.ecera.fusion.incomplete"));
            return true;
        }
        if (!player.getItemInHand(hand).isEmpty() && u.exchange(player, hand, side)) return true;
        sp.openMenu(u);
        return true;
    }
}
