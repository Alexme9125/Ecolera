package com.ecolera.ecera.config;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.rules.WorldRules;
import com.google.gson.JsonObject;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraftforge.common.crafting.conditions.ICondition;
import net.minecraftforge.common.crafting.conditions.IConditionSerializer;

/**
 * Extensible Forge 1.19.2 datapack recipe condition ({@code ecera:config_flag}) gating recipes by
 * Ecolera's {@link EceraConfig} flags or addon-registered evaluators.
 */
public final class SolarConfigRecipeCondition implements ICondition {

    public static final ResourceLocation ID = EceraBridgePlatform.rl("config_flag");

    private static final Map<String, BooleanSupplier> FLAG_EVALUATORS = new ConcurrentHashMap<>();

    static {
        registerBuiltInFlags();
    }

    private final String flag;

    public SolarConfigRecipeCondition(String flag) {
        this.flag = flag;
    }

    public String flag() {
        return flag;
    }

    /** Registers or overrides a custom {@code ecera:config_flag} evaluator for addon recipes. */
    public static void registerFlag(String flag, BooleanSupplier evaluator) {
        Objects.requireNonNull(flag, "flag");
        Objects.requireNonNull(evaluator, "evaluator");
        if (!flag.isBlank()) {
            FLAG_EVALUATORS.put(flag.trim().toLowerCase(Locale.ROOT), evaluator);
        }
    }

    @Override
    public ResourceLocation getID() {
        return ID;
    }

    @Override
    public boolean test(IContext context) {
        return evaluateFlag(flag);
    }

    /** Evaluates a named {@code ecera:config_flag} against current {@link EceraConfig} or addon flags. */
    public static boolean evaluateFlag(String flag) {
        if (flag == null || flag.isEmpty()) {
            return true;
        }
        if ("imaginary_gameplay".equals(flag)) return !WorldRules.disabled();
        BooleanSupplier evaluator = FLAG_EVALUATORS.get(flag.trim().toLowerCase(Locale.ROOT));
        return evaluator == null || evaluator.getAsBoolean();
    }

    private static void registerBuiltInFlags() {
        registerFlag("hard_recipes", EceraConfig::hardRecipes);
        registerFlag("hardrecipes", EceraConfig::hardRecipes);
        registerFlag("normal_recipes", () -> !EceraConfig.hardRecipes());
        registerFlag("easy_solar_recipe", EceraConfig::easySolarRecipe);
        registerFlag("easysolarrecipe", EceraConfig::easySolarRecipe);
        registerFlag("standard_solar_recipe", () -> !EceraConfig.easySolarRecipe());
        registerFlag(
                "advanced_solar_panel",
                () -> !EceraConfig.disableAdvancedSolarRecipe() && !EceraConfig.easySolarRecipe());
        registerFlag(
                "advanced_solar_panel_easy",
                () -> !EceraConfig.disableAdvancedSolarRecipe() && EceraConfig.easySolarRecipe());
        registerFlag(
                "hybrid_solar_panel",
                () -> !EceraConfig.disableHybridSolarRecipe() && EceraConfig.hardRecipes());
        registerFlag(
                "hybrid_solar_panel_normal",
                () -> !EceraConfig.disableHybridSolarRecipe() && !EceraConfig.hardRecipes());
        registerFlag("hybrid_solar_panel_any", () -> !EceraConfig.disableHybridSolarRecipe());
        registerFlag(
                "ultimate_hybrid_solar_panel",
                () -> !EceraConfig.disableUltimateSolarRecipe() && EceraConfig.hardRecipes());
        registerFlag(
                "ultimate_hybrid_solar_panel_normal",
                () -> !EceraConfig.disableUltimateSolarRecipe() && !EceraConfig.hardRecipes());
        registerFlag(
                "ultimate_hybrid_solar_panel_any", () -> !EceraConfig.disableUltimateSolarRecipe());
        registerFlag("quantum_solar_panel", () -> !EceraConfig.disableQuantumSolarRecipe());
        registerFlag("advanced_solar_helmet", () -> !EceraConfig.disableAdvancedHelmetRecipe());
        registerFlag("hybrid_solar_helmet", () -> !EceraConfig.disableHybridHelmetRecipe());
        registerFlag(
                "ultimate_hybrid_solar_helmet", () -> !EceraConfig.disableUltimateHelmetRecipe());
        registerFlag(
                "molecular_transformer", () -> !EceraConfig.disableMolecularTransformerRecipe());
    }

    /** Forge serializer registered with {@code CraftingHelper.register(...)}. */
    public static final class Serializer implements IConditionSerializer<SolarConfigRecipeCondition> {

        public static final Serializer INSTANCE = new Serializer();

        private Serializer() {}

        @Override
        public void write(JsonObject json, SolarConfigRecipeCondition value) {
            json.addProperty("flag", value.flag);
        }

        @Override
        public SolarConfigRecipeCondition read(JsonObject json) {
            return new SolarConfigRecipeCondition(GsonHelper.getAsString(json, "flag"));
        }

        @Override
        public ResourceLocation getID() {
            return ID;
        }
    }
}
