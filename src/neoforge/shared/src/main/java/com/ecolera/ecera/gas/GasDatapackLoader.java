package com.ecolera.ecera.gas;

import com.ecolera.ecera.common.gas.GasFuelDefinition;
import com.ecolera.ecera.common.gas.GasFuelRegistry;
import com.ecolera.ecera.common.gas.GasProcessMachine;
import com.ecolera.ecera.common.gas.GasProcessRecipe;
import com.ecolera.ecera.common.gas.GasProcessRegistry;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.util.GsonHelper;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Shared NeoForge datapack JSON parser for {@code data/<ns>/ecera_gas_fuels/*.json} and
 * {@code data/<ns>/ecera_gas_recipes/*.json}.
 */
public final class GasDatapackLoader {

    public static final String GAS_FUELS_FOLDER = "ecera_gas_fuels";
    public static final String GAS_RECIPES_FOLDER = "ecera_gas_recipes";

    private static final Logger LOG = LoggerFactory.getLogger(GasDatapackLoader.class);

    private GasDatapackLoader() {}

    /** Applies parsed datapack fuel JSON entries into {@link GasFuelRegistry#DEFAULT}. */
    public static void applyGasFuels(Map<String, Reader> sources) {
        List<GasFuelDefinition> parsed = new ArrayList<>();
        Predicate<String> modLoaded = mod -> ModList.get().isLoaded(mod);
        for (var entry : sources.entrySet()) {
            String derivedId = entry.getKey();
            try (Reader reader = entry.getValue()) {
                JsonElement root = JsonParser.parseReader(reader);
                if (!root.isJsonObject()) {
                    continue;
                }
                parseGasFuel(derivedId, root.getAsJsonObject()).ifPresent(parsed::add);
            } catch (Exception ex) {
                LOG.warn("Skipping invalid Ecolera gas fuel datapack entry {}: {}", derivedId, ex.getMessage());
            }
        }
        GasFuelRegistry.DEFAULT.replaceDatapackEntries(parsed, modLoaded);
    }

    /** Applies parsed datapack gas process JSON entries into {@link GasProcessRegistry#DEFAULT}. */
    public static void applyGasProcesses(Map<String, Reader> sources) {
        List<GasProcessRecipe> parsed = new ArrayList<>();
        Predicate<String> modLoaded = mod -> ModList.get().isLoaded(mod);
        for (var entry : sources.entrySet()) {
            String derivedId = entry.getKey();
            try (Reader reader = entry.getValue()) {
                JsonElement root = JsonParser.parseReader(reader);
                if (!root.isJsonObject()) {
                    continue;
                }
                parseGasProcess(derivedId, root.getAsJsonObject()).ifPresent(parsed::add);
            } catch (Exception ex) {
                LOG.warn(
                        "Skipping invalid Ecolera gas process datapack entry {}: {}",
                        derivedId,
                        ex.getMessage());
            }
        }
        GasProcessRegistry.DEFAULT.replaceDatapackEntries(parsed, modLoaded);
    }

    /** Parses a single {@code ecera_gas_fuels} JSON object into a {@link GasFuelDefinition}. */
    public static Optional<GasFuelDefinition> parseGasFuel(String derivedId, JsonObject json) {
        String id = GsonHelper.getAsString(json, "id", derivedId);
        String fluidId =
                json.has("fluid")
                        ? GsonHelper.getAsString(json, "fluid", "")
                        : GsonHelper.getAsString(json, "fluid_id", "");
        String fluidTag =
                json.has("fluid_tag")
                        ? GsonHelper.getAsString(json, "fluid_tag", "")
                        : GsonHelper.getAsString(json, "tag", "");
        int euPerBucket = GsonHelper.getAsInt(json, "eu_per_bucket", 0);
        int euPerTick = GsonHelper.getAsInt(json, "eu_per_tick", 0);
        int furnaceMbPerItem = GsonHelper.getAsInt(json, "furnace_mb_per_item", 0);
        String displayNameKey = GsonHelper.getAsString(json, "display_name_key", "");
        String requiredMod = GsonHelper.getAsString(json, "required_mod", "");
        if ((fluidId.isBlank() && fluidTag.isBlank()) || euPerBucket <= 0 || euPerTick <= 0) {
            return Optional.empty();
        }
        return Optional.of(
                new GasFuelDefinition(
                        id,
                        fluidId,
                        fluidTag,
                        euPerBucket,
                        euPerTick,
                        Math.max(0, furnaceMbPerItem),
                        displayNameKey,
                        requiredMod));
    }

    /** Parses a single {@code ecera_gas_recipes} JSON object into a {@link GasProcessRecipe}. */
    public static Optional<GasProcessRecipe> parseGasProcess(String derivedId, JsonObject json) {
        String id = GsonHelper.getAsString(json, "id", derivedId);
        var machineOpt = GasProcessMachine.fromName(GsonHelper.getAsString(json, "machine", ""));
        if (machineOpt.isEmpty()) {
            return Optional.empty();
        }
        String inputItemOrTag = "";
        if (json.has("input_item")) {
            inputItemOrTag = GsonHelper.getAsString(json, "input_item", "");
        } else if (json.has("input_tag")) {
            String tag = GsonHelper.getAsString(json, "input_tag", "").trim();
            if (!tag.isEmpty()) {
                inputItemOrTag = tag.startsWith("#") ? tag : "#" + tag;
            }
        }
        int inputCount = GsonHelper.getAsInt(json, "input_count", 1);
        String inputFluidOrTag = "";
        if (json.has("input_fluid")) {
            inputFluidOrTag = GsonHelper.getAsString(json, "input_fluid", "");
        } else if (json.has("input_fluid_tag")) {
            String tag = GsonHelper.getAsString(json, "input_fluid_tag", "").trim();
            if (!tag.isEmpty()) {
                inputFluidOrTag = tag.startsWith("#") ? tag : "#" + tag;
            }
        }
        int inputFluidMb = GsonHelper.getAsInt(json, "input_fluid_mb", 0);
        String outputFluid = GsonHelper.getAsString(json, "output_fluid", "");
        int outputFluidMb = GsonHelper.getAsInt(json, "output_fluid_mb", 0);
        int euCost = GsonHelper.getAsInt(json, "eu_cost", 0);
        int ticks = GsonHelper.getAsInt(json, "ticks", 100);
        int nutritionMult = GsonHelper.getAsInt(json, "nutrition_multiplier_mb", 0);
        String requiredMod = GsonHelper.getAsString(json, "required_mod", "");
        if (outputFluid.isBlank() || (outputFluidMb <= 0 && nutritionMult <= 0) || ticks <= 0) {
            return Optional.empty();
        }
        return Optional.of(
                new GasProcessRecipe(
                        id,
                        machineOpt.get(),
                        inputItemOrTag,
                        Math.max(1, inputCount),
                        inputFluidOrTag,
                        Math.max(0, inputFluidMb),
                        outputFluid,
                        Math.max(0, outputFluidMb),
                        Math.max(0, euCost),
                        ticks,
                        Math.max(0, nutritionMult),
                        requiredMod));
    }

    /** Strips folder prefix and {@code .json} suffix from a resource path to form {@code ns:id}. */
    public static String deriveEntryId(String namespace, String fullPath, String folder) {
        String path = fullPath;
        String prefix = folder + "/";
        if (path.startsWith(prefix)) {
            path = path.substring(prefix.length());
        }
        if (path.endsWith(".json")) {
            path = path.substring(0, path.length() - 5);
        }
        return namespace + ":" + path;
    }
}
