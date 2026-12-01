package com.ecolera.ecera.mixin;

import com.ecolera.ecera.bridge.EceraExternalRecipes;
import com.machinera.mhera.content.ProcessingMachine;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Injects Ecolera's registered processing recipes (such as ASP compressor recipes for Iridium
 * and Uranium ingots) into Machinera's {@code ProcessingRecipes#find}.
 */
@Mixin(targets = "com.machinera.mhera.content.ProcessingRecipes", remap = false)
public final class ProcessingRecipesMixin {

    @Inject(method = "find", at = @At("RETURN"), cancellable = true)
    private void ecera$findExternalProcessingRecipe(
            String machine,
            String input,
            Predicate<String> matchesTag,
            CallbackInfoReturnable<ProcessingMachine.Recipe> cir) {
        if (cir.getReturnValue() != null) {
            return;
        }
        var entry = EceraExternalRecipes.findProcessing(machine, input, matchesTag);
        if (entry != null) {
            cir.setReturnValue(
                    new ProcessingMachine.Recipe(
                            input, entry.inputCount(), entry.outputId(), entry.outputCount()));
        }
    }
}
