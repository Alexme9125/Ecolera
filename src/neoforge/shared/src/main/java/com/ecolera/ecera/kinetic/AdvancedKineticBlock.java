package com.ecolera.ecera.kinetic;

import com.ecolera.ecera.bridge.EceraPowerConnectable;
import com.ecolera.ecera.common.kinetic.KineticMachineTier;
import com.ecolera.ecera.common.kinetic.KineticTierSpec;
import com.ecolera.ecera.solar.EceraBaseBlock;
import com.ecolera.ecera.solar.SolarKineticModule;
import com.ecolera.ecera.solar.SolarPlatform;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Horizontal wind turbines and six-direction water turbines. */
public abstract class AdvancedKineticBlock extends EceraBaseBlock
        implements WrenchTarget, EceraPowerConnectable {

    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    private final KineticTierSpec kineticTierSpec;
    private final boolean waterType;
    private final Supplier<? extends BlockEntityType<? extends AdvancedKineticBlockEntity>>
            blockEntityType;

    protected AdvancedKineticBlock(
            Properties properties, KineticMachineTier kineticTier, boolean waterType) {
        this(properties, (KineticTierSpec) kineticTier, waterType, SolarKineticModule.KINETIC_GENERATOR_BE);
    }

    protected AdvancedKineticBlock(
            Properties properties, KineticTierSpec kineticTierSpec, boolean waterType) {
        this(properties, kineticTierSpec, waterType, SolarKineticModule.KINETIC_GENERATOR_BE);
    }

    protected AdvancedKineticBlock(
            Properties properties,
            KineticTierSpec kineticTierSpec,
            boolean waterType,
            Supplier<? extends BlockEntityType<? extends AdvancedKineticBlockEntity>>
                    blockEntityType) {
        super(properties);
        this.kineticTierSpec = Objects.requireNonNull(kineticTierSpec, "kineticTierSpec");
        this.waterType = waterType;
        this.blockEntityType = Objects.requireNonNull(blockEntityType, "blockEntityType");
    }

    /** Returns the open {@link KineticTierSpec} driving this kinetic generator. */
    public KineticTierSpec getKineticTierSpec() {
        return kineticTierSpec;
    }

    /** Returns the built-in {@link KineticMachineTier} (falls back to DURABLE for custom addon tiers). */
    public KineticMachineTier getKineticTier() {
        KineticMachineTier legacy = kineticTierSpec.legacyTier();
        return legacy != null ? legacy : KineticMachineTier.DURABLE;
    }

    protected Supplier<? extends BlockEntityType<? extends AdvancedKineticBlockEntity>>
            blockEntityType() {
        return blockEntityType;
    }

    /** Returns {@code true} for water kinetic generators and {@code false} for wind generators. */
    public boolean isWaterType() {
        return waterType;
    }

    /** Returns the block face where the 3D rotor mounts ({@code _front} cavity). */
    public abstract Direction getRotorFace(BlockState state);

    /** Returns the block face exposing KU to adjacent {@code mhera:kinetic_generator} ({@code _back}). */
    public Direction getOutputFace(BlockState state) {
        return getRotorFace(state).getOpposite();
    }

    /** Uses the same model-specific constructor on chunk reload as on placement. */
    public static AdvancedKineticBlockEntity createEntity(BlockPos pos, BlockState state) {
        return ((AdvancedKineticBlock) state.getBlock()).newBlockEntity(pos, state);
    }

    @Override
    public boolean eceraAcceptsCable(BlockState state, Direction side) {
        return getKineticTier().integrated();
    }

    @Override
    public AdvancedKineticBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        if (getKineticTier().integrated()) {
            return new IntegratedKineticBlockEntity(pos, state, getKineticTier());
        }
        return new AdvancedKineticBlockEntity(
                blockEntityType.get(), pos, state, kineticTierSpec, waterType);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (SolarPlatform.isClient(level) || type != blockEntityType.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (lvl instanceof ServerLevel server
                    && be instanceof AdvancedKineticBlockEntity kinetic) {
                kinetic.serverTick(server);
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
                && level.getBlockEntity(pos) instanceof AdvancedKineticBlockEntity kinetic) {
            serverPlayer.openMenu(kinetic, buf -> buf.writeBlockPos(pos));
        }
        return InteractionResult.CONSUME;
    }
}
