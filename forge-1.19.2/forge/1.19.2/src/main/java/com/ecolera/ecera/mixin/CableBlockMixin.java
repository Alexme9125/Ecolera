package com.ecolera.ecera.mixin;

import com.ecolera.ecera.bridge.EceraPowerConnectable;
import com.machinera.mhera.forge.content.CableBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Connects Machinera Forge 1.19.2 cables visually and physically to Ecolera power blocks. */
@Mixin(value = CableBlock.class, remap = false)
public abstract class CableBlockMixin {

    @Inject(method = "connects", at = @At("RETURN"), cancellable = true)
    private void ecera$connectPowerBlock(
            BlockState state, BlockState neighbor, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()
                && neighbor.getBlock() instanceof EceraPowerConnectable connectable
                && connectable.eceraAcceptsCable(neighbor, null)) {
            cir.setReturnValue(true);
        }
    }
}
