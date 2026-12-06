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
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Forge 1.19.2 server datapack reload listener loading {@code data/<ns>/ecera_gas_fuels/*.json}
 * and {@code data/<ns>/ecera_gas_recipes/*.json} with silent {@code required_mod} skipping.
 */
public final class GasDatapackLoader {

    public static final String GAS_FUELS_FOLDER = "ecera_gas_fuels";
    public static final String GAS_RECIPES_FOLDER = "ecera_gas_recipes";

    private static final Logger LOG = LoggerFactory.getLogger(GasDatapackLoader.class);

    private GasDatapackLoader() {}

    public static void register(IEventBus gameBus) {
        gameBus.addListener(GasDatapackLoader::onAddReloadListeners);
    }

    private static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener((ResourceManagerReloadListener) GasDatapackLoader::reloadAll);
    }

    private static void reloadAll(ResourceManager manager) {
        Predicate<String> modLoaded = mod -> ModList.get().isLoaded(mod);

        List<GasFuelDefinition> fuels = new ArrayList<>();
        for (var entry :
                manager.listResources(GAS_FUELS_FOLDER, rl -> rl.getPath().endsWith(".json"))
                        .entrySet()) {
            ResourceLocation rl = entry.getKey();
            Resource res = entry.getValue();
            String derivedId = deriveEntryId(rl, GAS_FUELS_FOLDER);
            try (Reader reader = res.openAsReader()) {
                JsonElement root = JsonParser.parseReader(reader);
                if (root.isJsonObject()) {
                    parseGasFuel(derivedId, root.getAsJsonObject()).ifPresent(fuels::add);
                }
            } catch (Exception ex) {
                LOG.warn("Skipping invalid Ecolera gas fuel datapack entry {}: {}", derivedId, ex.getMessage());
            }
        }
        GasFuelRegistry.DEFAULT.replaceDatapackEntries(fuels, modLoaded);

        List<GasProcessRecipe> recipes = new ArrayList<>();
        for (var entry :
                manager.listResources(GAS_RECIPES_FOLDER, rl -> rl.getPath().endsWith(".json"))
                        .entrySet()) {
            ResourceLocation rl = entry.getKey();
            Resource res = entry.getValue();
            String derivedId = deriveEntryId(rl, GAS_RECIPES_FOLDER);
            try (Reader reader = res.openAsReader()) {
                JsonElement root = JsonParser.parseReader(reader);
                if (root.isJsonObject()) {
                    parseGasProcess(derivedId, root.getAsJsonObject()).ifPresent(recipes::add);
                }
            } catch (Exception ex) {
                LOG.warn(
                        "Skipping invalid Ecolera gas process datapack entry {}: {}",
                        derivedId,
                        ex.getMessage());
            }
        }
        GasProcessRegistry.DEFAULT.replaceDatapackEntries(recipes, modLoaded);
    }

    private static Optional<GasFuelDefinition> parseGasFuel(String derivedId, JsonObject json) {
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

    private static Optional<GasProcessRecipe> parseGasProcess(String derivedId, JsonObject json) {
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

    private static String deriveEntryId(ResourceLocation rl, String folder) {
        String path = rl.getPath();
        String prefix = folder + "/";
        if (path.startsWith(prefix)) {
            path = path.substring(prefix.length());
        }
        if (path.endsWith(".json")) {
            path = path.substring(0, path.length() - 5);
        }
        return rl.getNamespace() + ":" + path;
    }
}
