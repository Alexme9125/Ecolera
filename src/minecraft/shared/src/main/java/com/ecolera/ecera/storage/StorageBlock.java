package com.ecolera.ecera.storage;

import com.ecolera.ecera.bridge.EceraPowerConnectable;
import com.ecolera.ecera.common.storage.StorageKind;
import com.ecolera.ecera.progress.ProgressPlatform;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** The part index is the offset in the cube. Shell blocks need no saved coordinates or ticker. */
public class StorageBlock extends StorageBlockBase implements EntityBlock, EceraPowerConnectable {
    static final IntegerProperty PART = IntegerProperty.create("part", 0, 27);
    static final int CORE = 5;
    final StorageKind kind;

    static StorageBlock create(Properties props, StorageKind kind) {
        return kind.tank() ? new StorageBlock(props, kind) : new CompressorBlock(props, kind);
    }

    StorageBlock(Properties props, StorageKind kind) {
        super(props);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(PART);
    }

    static BlockPos center(BlockPos pos, int part) {
        int i = part - 1;
        return pos.offset(1 - i % 3, -i / 9, 1 - (i / 3) % 3);
    }

    static int part(BlockPos center, BlockPos pos) {
        return CORE
                + pos.getX()
                - center.getX()
                + (pos.getZ() - center.getZ()) * 3
                + (pos.getY() - center.getY()) * 9;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return StorageUnit.create(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (!(level instanceof ServerLevel)
                || type != StorageRegistry.TYPE.get()
                || state.getValue(PART) != CORE) return null;
        return (world, pos, st, be) -> ((StorageUnit) be).tick((ServerLevel) world);
    }

    @Override
    public void onPlace(
            BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!old.is(this) && level instanceof ServerLevel server && state.getValue(PART) == 0)
            server.scheduleTick(pos, this, 1);
    }

    @Override
    public void tick(BlockState state, ServerLevel server, BlockPos pos, RandomSource random) {
        if (state.getValue(PART) == 0) StorageStructure.form(server, pos, this);
        else if (server.getBlockEntity(pos) instanceof StorageUnit unit)
            StorageStructure.recover(server, unit);
    }

    @Override
    public void setPlacedBy(
            Level level, BlockPos pos, BlockState state, LivingEntity owner, ItemStack stack) {
        super.setPlacedBy(level, pos, state, owner, stack);
        if (level instanceof ServerLevel server) StorageStructure.form(server, pos, this);
    }

    /** True for the eight-port energy storage component, including before assembly. */
    public boolean isEnergyHub() {
        return kind == StorageKind.HUB;
    }

    @Override
    public boolean eceraAcceptsCable(BlockState state, Direction side) {
        if (isEnergyHub()) return EnergyHubUnit.connects(state, side);
        return !kind.tank() && state.getValue(PART) != 0;
    }

    @Override
    public float getDestroyProgress(
            BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof StorageUnit unit && unit.occupied()) return 0;
        return super.getDestroyProgress(state, player, level, pos);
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
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp))
            return true;
        if (state.getValue(PART) == 0) StorageStructure.form(server, pos, this);
        if (level.getBlockEntity(pos) instanceof StorageUnit unit) {
            StorageUnit core = unit.core();
            if (core != null && StorageStructure.intact(server, core)) {
                if ((!kind.tank() || !core.exchange(sp, hand, side))
                        && sp.openMenu(core).isPresent()) {
                    if (!kind.tank() && sp.containerMenu instanceof StorageMenu menu)
                        menu.prefer(unit.corner(side), player.isShiftKeyDown());
                    if (kind != StorageKind.HUB)
                        ProgressPlatform.award(sp, "storage", kind.tank() ? "tank" : "compressor");
                }
                return true;
            }
            StorageStructure.recover(server, unit);
        }
        StorageAdapter.message(player, Component.translatable("gui.ecera.storage.unformed"));
        return true;
    }
}
