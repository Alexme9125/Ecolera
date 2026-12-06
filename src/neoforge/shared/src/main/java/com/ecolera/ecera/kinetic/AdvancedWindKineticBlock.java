package com.ecolera.ecera.kinetic;

import com.ecolera.ecera.common.kinetic.KineticMachineTier;
import com.ecolera.ecera.common.kinetic.KineticTierSpec;
import java.util.function.Supplier;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Horizontal 4-direction Wind Kinetic Generator block (built-in or addon {@link KineticTierSpec}). */
public class AdvancedWindKineticBlock extends AdvancedKineticBlock {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    public AdvancedWindKineticBlock(Properties properties, KineticMachineTier tier) {
        this(properties, (KineticTierSpec) tier);
    }

    public AdvancedWindKineticBlock(Properties properties, KineticTierSpec tierSpec) {
        super(properties, tierSpec, false);
        registerDefaultState(
                stateDefinition
                        .any()
                        .setValue(FACING, Direction.NORTH)
                        .setValue(ACTIVE, false));
    }

    public AdvancedWindKineticBlock(
            Properties properties,
            KineticTierSpec tierSpec,
            Supplier<? extends BlockEntityType<? extends AdvancedKineticBlockEntity>>
                    blockEntityType) {
        super(properties, tierSpec, false, blockEntityType);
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
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(ACTIVE, false);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public Direction getRotorFace(BlockState state) {
        return state.getValue(FACING);
    }
}
