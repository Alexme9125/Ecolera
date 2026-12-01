package com.ecolera.ecera.mixin;

import com.ecolera.ecera.bridge.EceraExternalRecipes;
import com.ecolera.ecera.common.util.ExternalWorkshopRecipeCache;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Injects Ecolera's registered canning bottle recipes ({@code canner_bottle}, shared by Machinera's
 * Canner mode 0, Solid Canner, and Classic Canner) and Metal Former extruding recipes
 * ({@code metal_former_extruding}) into Machinera's {@code WorkshopRecipes#forType}.
 *
 * <p>Because {@code WorkshopPlans#plan}, {@code acceptsCanningInput}, {@code storedInput}, and
 * {@code validAutomationInput} all consult {@code WorkshopRecipes#forType}, injecting here
 * automatically enables recipe execution AND slot/automation acceptance.
 */
@Mixin(targets = "com.machinera.mhera.industrial.WorkshopRecipes", remap = false)
public final class WorkshopRecipesMixin {

    @Unique
    private static final Logger ECC2_LOG = LoggerFactory.getLogger(WorkshopRecipesMixin.class);

    @Unique private static volatile MethodHandle ecera$stackCtor;
    @Unique private static volatile MethodHandle ecera$recipeCtor;
    @Unique private static volatile boolean ecera$ctorLookupFailed;

    @Unique
    private static final ExternalWorkshopRecipeCache ECC2_EXTRUDER_CACHE =
            new ExternalWorkshopRecipeCache();

    @Unique
    private static final ExternalWorkshopRecipeCache ECC2_CANNER_CACHE =
            new ExternalWorkshopRecipeCache();

    @Inject(method = "forType", at = @At("RETURN"), cancellable = true)
    private static void ecera$appendExternalWorkshopRecipes(
            String name, CallbackInfoReturnable<List<Object>> cir) {
        if ("metal_former_extruding".equals(name)) {
            if (EceraExternalRecipes.extruderRecipes().isEmpty()) {
                return;
            }
            var merged =
                    ECC2_EXTRUDER_CACHE.getOrMerge(
                            EceraExternalRecipes.revision(),
                            cir.getReturnValue(),
                            WorkshopRecipesMixin::ecera$buildExtruderAdditions);
            if (merged != null) {
                cir.setReturnValue(merged);
            }
        } else if ("canner_bottle".equals(name)) {
            if (EceraExternalRecipes.canningBottleRecipes().isEmpty()) {
                return;
            }
            var merged =
                    ECC2_CANNER_CACHE.getOrMerge(
                            EceraExternalRecipes.revision(),
                            cir.getReturnValue(),
                            WorkshopRecipesMixin::ecera$buildCannerAdditions);
            if (merged != null) {
                cir.setReturnValue(merged);
            }
        }
    }

    @Unique
    private static List<Object> ecera$buildExtruderAdditions() {
        if (!ecera$ensureHandles()) {
            return null;
        }
        var entries = EceraExternalRecipes.extruderRecipes();
        var additions = new ArrayList<Object>(entries.size());
        int idx = 0;
        for (var entry : entries) {
            var inputs =
                    ExternalWorkshopRecipeCache.nonNullListOf(
                            ecera$buildStack(entry.inputId(), entry.inputCount()));
            var outputs =
                    ExternalWorkshopRecipeCache.nonNullListOf(
                            ecera$buildStack(entry.outputId(), entry.outputCount()));
            Object recipe = ecera$buildRecipe("ecera:metal_former_extruding/" + (idx++), inputs, outputs);
            if (recipe != null) {
                additions.add(recipe);
            }
        }
        return additions;
    }

    @Unique
    private static List<Object> ecera$buildCannerAdditions() {
        if (!ecera$ensureHandles()) {
            return null;
        }
        var entries = EceraExternalRecipes.canningBottleRecipes();
        var additions = new ArrayList<Object>(entries.size());
        int idx = 0;
        for (var entry : entries) {
            var inputs =
                    ExternalWorkshopRecipeCache.nonNullListOf(
                            ecera$buildStack(entry.containerId(), entry.containerCount()),
                            ecera$buildStack(entry.ingredientId(), entry.ingredientCount()));
            var outputs =
                    ExternalWorkshopRecipeCache.nonNullListOf(
                            ecera$buildStack(entry.outputId(), entry.outputCount()));
            Object recipe = ecera$buildRecipe("ecera:canner_bottle/" + (idx++), inputs, outputs);
            if (recipe != null) {
                additions.add(recipe);
            }
        }
        return additions;
    }

    @Unique
    private static boolean ecera$ensureHandles() {
        if (ecera$ctorLookupFailed) {
            return false;
        }
        if (ecera$stackCtor != null && ecera$recipeCtor != null) {
            return true;
        }
        try {
            var lookup = MethodHandles.lookup();
            var stackClass = Class.forName("com.machinera.mhera.industrial.WorkshopRecipes$Stack");
            var recipeClass =
                    Class.forName("com.machinera.mhera.industrial.WorkshopRecipes$Recipe");
            ecera$stackCtor =
                    lookup.findConstructor(
                            stackClass, MethodType.methodType(void.class, String.class, int.class));
            ecera$recipeCtor =
                    lookup.findConstructor(
                            recipeClass,
                            MethodType.methodType(
                                    void.class, String.class, List.class, List.class, Map.class));
            return true;
        } catch (ReflectiveOperationException failure) {
            ecera$ctorLookupFailed = true;
            ECC2_LOG.error("Failed to bind WorkshopRecipes constructors", failure);
            return false;
        }
    }

    @Unique
    private static Object ecera$buildStack(String id, int count) {
        try {
            return ecera$stackCtor.invoke(id, count);
        } catch (Throwable failure) {
            ECC2_LOG.error("Failed to instantiate WorkshopRecipes.Stack({}, {})", id, count, failure);
            return null;
        }
    }

    @Unique
    private static Object ecera$buildRecipe(String id, List<Object> inputs, List<Object> outputs) {
        if (ExternalWorkshopRecipeCache.hasNullElement(inputs)
                || ExternalWorkshopRecipeCache.hasNullElement(outputs)) {
            return null;
        }
        try {
            return ecera$recipeCtor.invoke(id, inputs, outputs, Map.of());
        } catch (Throwable failure) {
            ECC2_LOG.error("Failed to instantiate WorkshopRecipes.Recipe({})", id, failure);
            return null;
        }
    }
}
