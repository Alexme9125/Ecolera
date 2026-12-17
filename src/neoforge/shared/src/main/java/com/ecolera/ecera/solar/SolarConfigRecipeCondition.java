package com.ecolera.ecera.solar;

import com.ecolera.ecera.config.EceraConfig;
import com.ecolera.ecera.rules.WorldRules;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import net.neoforged.neoforge.common.conditions.ICondition;

/**
 * Extensible NeoForge datapack recipe condition ({@code ecera:config_flag}) and runtime recipe
 * toggle registry driven by {@link EceraConfig} and addon-registered evaluators.
 */
public record SolarConfigRecipeCondition(String flag, boolean expected) implements ICondition {

    private static final Map<String, BooleanSupplier> FLAG_EVALUATORS = new ConcurrentHashMap<>();
    private static final Map<String, BooleanSupplier> DISABLE_RULES = new ConcurrentHashMap<>();

    static {
        registerBuiltInFlags();
        registerBuiltInDisableRules();
    }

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

    /** Registers or overrides a custom {@code ecera:config_flag} evaluator for addon recipes. */
    public static void registerFlag(String flag, BooleanSupplier evaluator) {
        Objects.requireNonNull(flag, "flag");
        Objects.requireNonNull(evaluator, "evaluator");
        if (!flag.isBlank()) {
            FLAG_EVALUATORS.put(flag.trim().toLowerCase(Locale.ROOT), evaluator);
        }
    }

    /** Registers or overrides a runtime recipe disable predicate for a full namespaced recipe ID. */
    public static void registerRecipeDisableRule(String recipeId, BooleanSupplier disabled) {
        Objects.requireNonNull(recipeId, "recipeId");
        Objects.requireNonNull(disabled, "disabled");
        if (!recipeId.isBlank()) {
            DISABLE_RULES.put(recipeId.trim().toLowerCase(Locale.ROOT), disabled);
        }
    }

    @Override
    public boolean test(IContext context) {
        return evaluateFlag(flag) == expected;
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }

    /** Evaluates a named {@link EceraConfig} or addon-registered recipe toggle flag. */
    public static boolean evaluateFlag(String flag) {
        if (flag == null || flag.isEmpty()) {
            return true;
        }
        if ("imaginary_gameplay".equals(flag)) return !WorldRules.disabled();
        BooleanSupplier evaluator = FLAG_EVALUATORS.get(flag.trim().toLowerCase(Locale.ROOT));
        return evaluator == null || evaluator.getAsBoolean();
    }

    /** Returns {@code true} if {@code recipeId} is disabled by a built-in or addon config rule. */
    public static boolean isRecipeDisabledByConfig(String recipeId) {
        if (recipeId == null || recipeId.isEmpty()) {
            return false;
        }
        BooleanSupplier rule = DISABLE_RULES.get(recipeId.trim().toLowerCase(Locale.ROOT));
        return rule != null && rule.getAsBoolean();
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

    private static void registerBuiltInDisableRules() {
        registerRecipeDisableRule(
                "ecera:advanced_solar_panel",
                () -> EceraConfig.disableAdvancedSolarRecipe() || EceraConfig.easySolarRecipe());
        registerRecipeDisableRule(
                "ecera:advanced_solar_panel_easy",
                () -> EceraConfig.disableAdvancedSolarRecipe() || !EceraConfig.easySolarRecipe());
        registerRecipeDisableRule(
                "ecera:hybrid_solar_panel",
                () -> EceraConfig.disableHybridSolarRecipe() || !EceraConfig.hardRecipes());
        registerRecipeDisableRule(
                "ecera:hybrid_solar_panel_normal",
                () -> EceraConfig.disableHybridSolarRecipe() || EceraConfig.hardRecipes());
        registerRecipeDisableRule(
                "ecera:hybrid_solar_panel_split", EceraConfig::disableHybridSolarRecipe);
        registerRecipeDisableRule(
                "ecera:ultimate_hybrid_solar_panel",
                () -> EceraConfig.disableUltimateSolarRecipe() || !EceraConfig.hardRecipes());
        registerRecipeDisableRule(
                "ecera:ultimate_hybrid_solar_panel_normal",
                () -> EceraConfig.disableUltimateSolarRecipe() || EceraConfig.hardRecipes());
        registerRecipeDisableRule(
                "ecera:ultimate_hybrid_solar_panel_8x", EceraConfig::disableUltimateSolarRecipe);
        registerRecipeDisableRule(
                "ecera:quantum_solar_panel", EceraConfig::disableQuantumSolarRecipe);
        registerRecipeDisableRule(
                "ecera:advanced_solar_helmet", EceraConfig::disableAdvancedHelmetRecipe);
        registerRecipeDisableRule(
                "ecera:hybrid_solar_helmet", EceraConfig::disableHybridHelmetRecipe);
        registerRecipeDisableRule(
                "ecera:ultimate_hybrid_solar_helmet", EceraConfig::disableUltimateHelmetRecipe);
        registerRecipeDisableRule(
                "ecera:ultimate_hybrid_solar_helmet_upgrade",
                EceraConfig::disableUltimateHelmetRecipe);
        registerRecipeDisableRule(
                "ecera:molecular_transformer", EceraConfig::disableMolecularTransformerRecipe);
    }
}
