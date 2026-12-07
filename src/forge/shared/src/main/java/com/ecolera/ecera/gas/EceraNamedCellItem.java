package com.ecolera.ecera.gas;

import com.ecolera.ecera.registry.EceraRegistries;
import com.machinera.mhera.logistics.CellItem;
import com.machinera.mhera.logistics.CellPlatform;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

/**
 * Full 1000 mB named Ecolera fluid cell item ({@code water_gas_cell}, {@code natural_gas_cell},
 * {@code culture_medium_cell}, {@code basic_culture_medium_cell}). Biogas reuses {@code
 * mhera:biogas_cell} natively.
 *
 * <p>Attaches a Forge {@code IFluidHandlerItem} capability via Machinera's public
 * {@link CellPlatform#createFluidCapability(ItemStack)} so emptying automatically converts into
 * {@code mhera:fluid_cell} (or {@code mhera:empty_cell} for {@code basic_culture_medium_cell}) and
 * interacts natively with Machinera tanks, pipes, and machines.
 */
public final class EceraNamedCellItem extends Item {

    private final String fluidTranslationKey;

    public EceraNamedCellItem(String fluidTranslationKey) {
        super(EceraRegistries.tabItemProperties().stacksTo(64));
        this.fluidTranslationKey = fluidTranslationKey;
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return CellPlatform.createFluidCapability(stack);
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return CellPlatform.hasEncodedFluid(stack) ? 1 : super.getMaxStackSize(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        Level level = ctx.getLevel();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel) {
            return CellItem.interactWithBlock(
                            serverLevel,
                            ctx.getClickedPos(),
                            ctx.getClickedFace(),
                            player,
                            ctx.getHand())
                    ? InteractionResult.CONSUME
                    : InteractionResult.PASS;
        }
        return FluidUtil.getFluidHandler(level, ctx.getClickedPos(), ctx.getClickedFace())
                        .isPresent()
                ? InteractionResult.SUCCESS
                : InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            @Nullable Level level,
            List<Component> tooltip,
            TooltipFlag flag) {
        if (CellPlatform.containsFluid(stack)) {
            tooltip.add(
                    Component.translatable(
                                    "tooltip.ecera.cell.contents",
                                    Component.translatable(fluidTranslationKey))
                            .withStyle(ChatFormatting.AQUA));
        }
    }
}
