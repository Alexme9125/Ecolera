package com.ecolera.ecera.solar;

import com.ecolera.ecera.config.EceraConfig;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Locale;
import net.neoforged.neoforge.common.conditions.ICondition;

/**
 * Optional NeoForge datapack recipe condition ({@code ecera:config_flag}) and runtime recipe toggle
 * evaluator driven by {@link EceraConfig}.
 */
public record SolarConfigRecipeCondition(String flag, boolean expected) implements ICondition {

    public static final MapCodec<SolarConfigRecipeCondition> CODEC =
            RecordCodecBuilder.mapCodec(
                    instance ->
                            instance.group(
                                            Codec.STRING
                                                    .fieldOf("flag")
                                                    .forGetter(SolarConfigRecipeCondition::flag),
                                            Codec.BOOL
                                                    .optionalFieldOf("expected", true)
                                                    .forGetter(
                                                            SolarConfigRecipeCondition::expected))
                                    .apply(instance, SolarConfigRecipeCondition::new));

    @Override
    public boolean test(IContext context) {
        return evaluateFlag(flag) == expected;
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }

    /** Evaluates a named {@link EceraConfig} recipe toggle flag. */
    public static boolean evaluateFlag(String flag) {
        if (flag == null || flag.isEmpty()) {
            return true;
        }
        return switch (flag.toLowerCase(Locale.ROOT)) {
            case "hard_recipes", "hardrecipes" -> EceraConfig.hardRecipes();
            case "normal_recipes" -> !EceraConfig.hardRecipes();
            case "easy_solar_recipe", "easysolarrecipe" -> EceraConfig.easySolarRecipe();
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

    /**
     * Returns {@code true} if an {@code ecera} crafting recipe path is disabled by current
     * {@link EceraConfig} recipe flags.
     */
    public static boolean isRecipeDisabledByConfig(String recipeId) {
        if (recipeId == null || !recipeId.startsWith("ecera:")) {
            return false;
        }
        String path = recipeId.substring("ecera:".length());
        return switch (path) {
            case "advanced_solar_panel" ->
                    EceraConfig.disableAdvancedSolarRecipe() || EceraConfig.easySolarRecipe();
            case "advanced_solar_panel_easy" ->
                    EceraConfig.disableAdvancedSolarRecipe() || !EceraConfig.easySolarRecipe();
            case "hybrid_solar_panel" ->
                    EceraConfig.disableHybridSolarRecipe() || !EceraConfig.hardRecipes();
            case "hybrid_solar_panel_normal" ->
                    EceraConfig.disableHybridSolarRecipe() || EceraConfig.hardRecipes();
            case "hybrid_solar_panel_split" -> EceraConfig.disableHybridSolarRecipe();
            case "ultimate_hybrid_solar_panel" ->
                    EceraConfig.disableUltimateSolarRecipe() || !EceraConfig.hardRecipes();
            case "ultimate_hybrid_solar_panel_normal" ->
                    EceraConfig.disableUltimateSolarRecipe() || EceraConfig.hardRecipes();
            case "ultimate_hybrid_solar_panel_8x" -> EceraConfig.disableUltimateSolarRecipe();
            case "quantum_solar_panel" -> EceraConfig.disableQuantumSolarRecipe();
            case "advanced_solar_helmet" -> EceraConfig.disableAdvancedHelmetRecipe();
            case "hybrid_solar_helmet" -> EceraConfig.disableHybridHelmetRecipe();
            case "ultimate_hybrid_solar_helmet", "ultimate_hybrid_solar_helmet_upgrade" ->
                    EceraConfig.disableUltimateHelmetRecipe();
            case "molecular_transformer" -> EceraConfig.disableMolecularTransformerRecipe();
            default -> false;
        };
    }
}
