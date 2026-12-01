package com.ecolera.ecera.giant;

import com.ecolera.ecera.bridge.EceraWrenchHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** NeoForge 1.21.1 base block bridging interaction and removal lifecycle hooks. */
public abstract class EceraBlockBase extends Block {

    protected EceraBlockBase(Properties properties) {
        super(properties);
    }

    /** Handles block right-click interaction across 1.21.1 and 26.x. */
    protected abstract boolean onUseBlock(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            Direction hitFace);

    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        if (EceraWrenchHelper.tryHandleThirdPartyWrench(
                this, state, level, pos, player, hand, hit.getDirection())) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return onUseBlock(state, level, pos, player, hand, hit.getDirection())
                ? ItemInteractionResult.SUCCESS
                : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return onUseBlock(state, level, pos, player, InteractionHand.MAIN_HAND, hit.getDirection())
                ? InteractionResult.SUCCESS
                : InteractionResult.PASS;
    }

    @Override
    protected void onRemove(
            BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())
                && level instanceof ServerLevel server
                && level.getBlockEntity(pos) instanceof EceraBlockEntityBase entity) {
            entity.onRemovedFromWorld(server, pos, state);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
