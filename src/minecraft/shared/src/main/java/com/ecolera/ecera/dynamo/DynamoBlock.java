package com.ecolera.ecera.dynamo;

import com.ecolera.ecera.bridge.EceraPowerConnectable;
import com.ecolera.ecera.common.kinetic.DynamoTier;
import com.machinera.mhera.wrench.WrenchTarget;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.Locale;

/** Standalone KU converter. Any free face can carry an FE cable. */
public class DynamoBlock extends DynamoBlockBase
        implements EntityBlock, EceraPowerConnectable, WrenchTarget {
    static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    final DynamoTier tier;

    static DynamoBlock create(Properties props, DynamoTier tier) {
        return tier == DynamoTier.DUAL ? new Dual(props) : new DynamoBlock(props, tier);
    }

    private DynamoBlock(Properties props, DynamoTier tier) {
        super(props);
        this.tier = tier;
        registerDefaultState(defaultBlockState().setValue(ACTIVE, false));
    }

    /** Combined input and output limits for the item tooltip. */
    public MutableComponent rating() {
        return Component.translatable(
                "tooltip.ecera.dynamo",
                String.format(Locale.ROOT, "%,d", tier.rate),
                String.format(Locale.ROOT, "%,d", tier.capacity));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    boolean shaft(BlockState state, Direction side) {
        return tier == DynamoTier.QUANTUM || side.getAxis().isHorizontal();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DynamoUnit(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (!(level instanceof ServerLevel server) || type != DynamoRegistry.TYPE.get())
            return null;
        return (world, pos, st, entity) -> ((DynamoUnit) entity).tick(server);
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
        if (player instanceof ServerPlayer server
                && level.getBlockEntity(pos) instanceof DynamoUnit machine) {
            server.openMenu(machine);
        }
        return true;
    }

    /** Align both opposing couplings with the clicked face, including vertical shafts. */
    private static final class Dual extends DynamoBlock {
        Dual(Properties props) {
            super(props, DynamoTier.DUAL);
            registerDefaultState(
                    defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(
                StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(BlockStateProperties.FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState()
                    .setValue(BlockStateProperties.FACING, context.getClickedFace());
        }

        @Override
        public BlockState rotate(BlockState state, Rotation rotation) {
            return state.setValue(
                    BlockStateProperties.FACING,
                    rotation.rotate(state.getValue(BlockStateProperties.FACING)));
        }

        @Override
        boolean shaft(BlockState state, Direction side) {
            return state.getValue(BlockStateProperties.FACING).getAxis() == side.getAxis();
        }
    }
}
