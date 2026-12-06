package com.ecolera.ecera.solar;

import com.ecolera.ecera.bridge.EceraPowerConnectable;
import com.ecolera.ecera.common.solar.SolarTier;
import com.ecolera.ecera.common.solar.SolarTierSpec;
import com.machinera.mhera.wrench.WrenchTarget;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * high-tier solar panel generator block (Advanced, Hybrid, Ultimate Hybrid, or Quantum).
 *
 * <p>Connects to Machinera power cables on all six faces via {@link EceraPowerConnectable}.
 */
public class SolarPanelBlock extends EceraBaseBlock
        implements EceraPowerConnectable, WrenchTarget {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    private final SolarTierSpec tierSpec;
    private final Supplier<? extends BlockEntityType<? extends SolarPanelBlockEntity>>
            blockEntityType;

    /** Creates a solar panel block for a built-in {@link SolarTier}. */
    public SolarPanelBlock(Properties properties, SolarTier tier) {
        this(properties, (SolarTierSpec) tier, SolarKineticModule.SOLAR_PANEL_BE);
    }

    /** Creates a solar panel block for any open {@link SolarTierSpec}. */
    public SolarPanelBlock(Properties properties, SolarTierSpec tierSpec) {
        this(properties, tierSpec, SolarKineticModule.SOLAR_PANEL_BE);
    }

    /** Creates a solar panel block bound to an external {@link BlockEntityType}. */
    public SolarPanelBlock(
            Properties properties,
            SolarTierSpec tierSpec,
            Supplier<? extends BlockEntityType<? extends SolarPanelBlockEntity>> blockEntityType) {
        super(properties);
        this.tierSpec = Objects.requireNonNull(tierSpec, "tierSpec");
        this.blockEntityType = Objects.requireNonNull(blockEntityType, "blockEntityType");
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    /** Returns the open {@link SolarTierSpec} represented by this block. */
    public SolarTierSpec getSolarTierSpec() {
        return tierSpec;
    }

    /** Returns the built-in {@link SolarTier} (falls back to ADVANCED for custom addon tiers). */
    public SolarTier getSolarTier() {
        SolarTier legacy = tierSpec.legacyTier();
        return legacy != null ? legacy : SolarTier.ADVANCED;
    }

    protected Supplier<? extends BlockEntityType<? extends SolarPanelBlockEntity>>
            blockEntityType() {
        return blockEntityType;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SolarPanelBlockEntity(blockEntityType.get(), pos, state, tierSpec);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (SolarPlatform.isClient(level) || type != blockEntityType.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (lvl instanceof ServerLevel server && be instanceof SolarPanelBlockEntity panel) {
                panel.serverTick(server);
            }
        };
    }

    @Override
    protected InteractionResult onEceraUse(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        if (SolarPlatform.isClient(level)) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof SolarPanelBlockEntity panel) {
            serverPlayer.openMenu(panel, buf -> buf.writeBlockPos(pos));
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean eceraAcceptsCable(BlockState state, Direction side) {
        return true;
    }
}
