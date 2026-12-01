package com.ecolera.ecera.config;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraftforge.common.crafting.conditions.ICondition;
import net.minecraftforge.common.crafting.conditions.IConditionSerializer;

/**
 * Forge 1.19.2 datapack recipe condition ({@code ecera:config_flag}) gating recipes by Ecolera's
 * {@link EceraConfig} difficulty and recipe enable/disable flags.
 */
public final class SolarConfigRecipeCondition implements ICondition {

    public static final ResourceLocation ID = EceraBridgePlatform.rl("config_flag");

    private final String flag;

    public SolarConfigRecipeCondition(String flag) {
        this.flag = flag;
    }

    public String flag() {
        return flag;
    }

    @Override
    public ResourceLocation getID() {
        return ID;
    }

    @Override
    public boolean test(IContext context) {
        return evaluateFlag(flag);
    }

    /** Evaluates a named {@code ecera:config_flag} against current {@link EceraConfig} settings. */
    public static boolean evaluateFlag(String flag) {
        return switch (flag) {
            case "hard_recipes" -> EceraConfig.hardRecipes();
            case "normal_recipes" -> !EceraConfig.hardRecipes();
            case "easy_solar_recipe" -> EceraConfig.easySolarRecipe();
            case "standard_solar_recipe" -> !EceraConfig.easySolarRecipe();
            case "advanced_solar_panel" ->
                    !EceraConfig.disableAdvancedSolarRecipe() && !EceraConfig.easySolarRecipe();
            case "advanced_solar_panel_easy" ->
                    !EceraConfig.disableAdvancedSolarRecipe() && EceraConfig.easySolarRecipe();
            case "hybrid_solar_panel" ->
                    !EceraConfig.disableHybridSolarRecipe() && EceraConfig.hardRecipes();
            case "hybrid_solar_panel_normal" ->
                    !EceraConfig.disableHybridSolarRecipe() && !EceraConfig.hardRecipes();
            case "hybrid_solar_panel_any" -> !EceraConfig.disableHybridSolarRecipe();
            case "ultimate_hybrid_solar_panel" ->
                    !EceraConfig.disableUltimateSolarRecipe() && EceraConfig.hardRecipes();
            case "ultimate_hybrid_solar_panel_normal" ->
                    !EceraConfig.disableUltimateSolarRecipe() && !EceraConfig.hardRecipes();
            case "ultimate_hybrid_solar_panel_any" -> !EceraConfig.disableUltimateSolarRecipe();
            case "quantum_solar_panel" -> !EceraConfig.disableQuantumSolarRecipe();
            case "advanced_solar_helmet" -> !EceraConfig.disableAdvancedHelmetRecipe();
            case "hybrid_solar_helmet" -> !EceraConfig.disableHybridHelmetRecipe();
            case "ultimate_hybrid_solar_helmet" -> !EceraConfig.disableUltimateHelmetRecipe();
            case "molecular_transformer" -> !EceraConfig.disableMolecularTransformerRecipe();
            default -> true;
        };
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
