package com.ecolera.ecera.kinetic;

import com.ecolera.ecera.common.kinetic.KineticMachineTier;
import com.ecolera.ecera.common.kinetic.KineticTierSpec;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** 6-direction Water Kinetic Generator block (built-in or addon {@link KineticTierSpec}). */
public class AdvancedWaterKineticBlock extends AdvancedKineticBlock {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;

    public AdvancedWaterKineticBlock(Properties properties, KineticMachineTier tier) {
        this(properties, (KineticTierSpec) tier);
    }

    public AdvancedWaterKineticBlock(Properties properties, KineticTierSpec tierSpec) {
        super(properties, tierSpec, true);
        registerDefaultState(
                stateDefinition
                        .any()
                        .setValue(FACING, Direction.NORTH)
                        .setValue(ACTIVE, false));
    }

    public AdvancedWaterKineticBlock(
            Properties properties,
            KineticTierSpec tierSpec,
            Supplier<? extends BlockEntityType<? extends AdvancedKineticBlockEntity>>
                    blockEntityType) {
        super(properties, tierSpec, true, blockEntityType);
        registerDefaultState(
                stateDefinition
                        .any()
                        .setValue(FACING, Direction.NORTH)
                        .setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
                .setValue(FACING, context.getNearestLookingDirection().getOpposite())
                .setValue(ACTIVE, false);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public boolean wrenchSide(BlockState state, Direction side) {
        return side != null;
    }

    @Override
    public boolean wrenchTurn(ServerLevel level, BlockPos pos, BlockState state, Direction side) {
        if (side == null || state.getValue(FACING) == side) {
            return false;
        }
        level.setBlock(pos, state.setValue(FACING, side), Block.UPDATE_ALL);
        return true;
    }

    @Override
    public Direction getRotorFace(BlockState state) {
        return state.getValue(FACING);
    }
}
