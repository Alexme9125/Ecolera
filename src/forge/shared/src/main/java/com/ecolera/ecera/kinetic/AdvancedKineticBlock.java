package com.ecolera.ecera.kinetic;

import com.ecolera.ecera.bridge.EceraPowerConnectable;
import com.ecolera.ecera.bridge.EceraWrenchHelper;
import com.ecolera.ecera.bridge.ForgeCompat;
import com.ecolera.ecera.common.kinetic.KineticMachineTier;
import com.ecolera.ecera.common.kinetic.KineticTierSpec;
import com.ecolera.ecera.solar.SolarKineticRegistry;
import com.machinera.mhera.wrench.WrenchTarget;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

/** Horizontal wind turbines and six-direction water turbines. */
public class AdvancedKineticBlock extends Block
        implements EntityBlock, WrenchTarget, EceraPowerConnectable {

    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    private final boolean water;
    private final KineticTierSpec tierSpec;
    private final Supplier<? extends BlockEntityType<? extends AdvancedKineticBlockEntity>>
            blockEntityType;

    protected AdvancedKineticBlock(boolean water, KineticMachineTier tier) {
        this(defaultProperties(), water, (KineticTierSpec) tier, SolarKineticRegistry.ADVANCED_KINETIC_BE);
    }

    protected AdvancedKineticBlock(boolean water, KineticTierSpec tierSpec) {
        this(defaultProperties(), water, tierSpec, SolarKineticRegistry.ADVANCED_KINETIC_BE);
    }

    protected AdvancedKineticBlock(
            Properties properties,
            boolean water,
            KineticTierSpec tierSpec,
            Supplier<? extends BlockEntityType<? extends AdvancedKineticBlockEntity>>
                    blockEntityType) {
        super(properties);
        this.water = water;
        this.tierSpec = Objects.requireNonNull(tierSpec, "tierSpec");
        this.blockEntityType = Objects.requireNonNull(blockEntityType, "blockEntityType");
        registerDefaultState(
                stateDefinition
                        .any()
                        .setValue(facingProperty(), Direction.NORTH)
                        .setValue(ACTIVE, Boolean.FALSE));
    }

    public static Properties defaultProperties() {
        return ForgeCompat.metalBlockProperties()
                .strength(3.5f, 6.0f)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops();
    }

    public static AdvancedKineticBlock wind(KineticMachineTier tier) {
        return new WindBlock(tier);
    }

    public static AdvancedKineticBlock wind(KineticTierSpec tierSpec) {
        return new WindBlock(tierSpec);
    }

    public static AdvancedKineticBlock wind(
            Properties properties,
            KineticTierSpec tierSpec,
            Supplier<? extends BlockEntityType<? extends AdvancedKineticBlockEntity>>
                    blockEntityType) {
        return new WindBlock(properties, tierSpec, blockEntityType);
    }

    public static AdvancedKineticBlock water(KineticMachineTier tier) {
        return new WaterBlock(tier);
    }

    public static AdvancedKineticBlock water(KineticTierSpec tierSpec) {
        return new WaterBlock(tierSpec);
    }

    public static AdvancedKineticBlock water(
            Properties properties,
            KineticTierSpec tierSpec,
            Supplier<? extends BlockEntityType<? extends AdvancedKineticBlockEntity>>
                    blockEntityType) {
        return new WaterBlock(properties, tierSpec, blockEntityType);
    }

    public boolean isWater() {
        return water;
    }

    public KineticTierSpec tierSpec() {
        return tierSpec;
    }

    public KineticMachineTier tier() {
        KineticMachineTier legacy = tierSpec.legacyTier();
        return legacy != null ? legacy : KineticMachineTier.DURABLE;
    }

    protected Supplier<? extends BlockEntityType<? extends AdvancedKineticBlockEntity>>
            blockEntityType() {
        return blockEntityType;
    }

    public DirectionProperty facingProperty() {
        return water ? BlockStateProperties.FACING : BlockStateProperties.HORIZONTAL_FACING;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(facingProperty(), ACTIVE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction dir =
                water
                        ? ctx.getNearestLookingDirection().getOpposite()
                        : ctx.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(facingProperty(), dir).setValue(ACTIVE, Boolean.FALSE);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        DirectionProperty prop = facingProperty();
        return state.setValue(prop, rotation.rotate(state.getValue(prop)));
    }

    /** Uses the same model-specific constructor on chunk reload as on placement. */
    public static AdvancedKineticBlockEntity createEntity(BlockPos pos, BlockState state) {
        return ((AdvancedKineticBlock) state.getBlock()).newBlockEntity(pos, state);
    }

    @Override
    public boolean eceraAcceptsCable(BlockState state, Direction side) {
        return tier().integrated();
    }

    @Override
    public AdvancedKineticBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        if (tier().integrated()) {
            return new IntegratedKineticBlockEntity(pos, state, tier());
        }
        return new AdvancedKineticBlockEntity(blockEntityType.get(), pos, state, water, tierSpec);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return type == blockEntityType.get()
                ? (lvl, pos, st, be) -> ((AdvancedKineticBlockEntity) be).serverTick()
                : null;
    }

    @Override
    public InteractionResult use(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        if (EceraWrenchHelper.tryHandleThirdPartyWrench(
                this, state, level, pos, player, hand, hit.getDirection())) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide
                && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof AdvancedKineticBlockEntity gen) {
            NetworkHooks.openScreen(serverPlayer, gen, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(
            BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())
                && level.getBlockEntity(pos) instanceof AdvancedKineticBlockEntity gen) {
            Containers.dropContents(level, pos, gen.dropInventory());
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            @Nullable BlockGetter level,
            List<Component> tooltip,
            TooltipFlag flag) {
        tooltip.add(Component.translatable(tierSpec.tooltipKey()).withStyle(ChatFormatting.AQUA));
    }

    private static final class WindBlock extends AdvancedKineticBlock {
        WindBlock(KineticTierSpec tierSpec) {
            super(false, tierSpec);
        }

        WindBlock(
                Properties properties,
                KineticTierSpec tierSpec,
                Supplier<? extends BlockEntityType<? extends AdvancedKineticBlockEntity>> beType) {
            super(properties, false, tierSpec, beType);
        }

        @Override
        public DirectionProperty facingProperty() {
            return BlockStateProperties.HORIZONTAL_FACING;
        }
    }

    private static final class WaterBlock extends AdvancedKineticBlock {
        WaterBlock(KineticTierSpec tierSpec) {
            super(true, tierSpec);
        }

        WaterBlock(
                Properties properties,
                KineticTierSpec tierSpec,
                Supplier<? extends BlockEntityType<? extends AdvancedKineticBlockEntity>> beType) {
            super(properties, true, tierSpec, beType);
        }

        @Override
        public DirectionProperty facingProperty() {
            return BlockStateProperties.FACING;
        }

        @Override
        public boolean wrenchSide(BlockState state, Direction side) {
            return side != null;
        }

        @Override
        public boolean wrenchTurn(ServerLevel level, BlockPos pos, BlockState state, Direction side) {
            if (side == null || state.getValue(BlockStateProperties.FACING) == side) {
                return false;
            }
            level.setBlock(
                    pos, state.setValue(BlockStateProperties.FACING, side), Block.UPDATE_ALL);
            return true;
        }
    }
}
