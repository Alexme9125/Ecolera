package com.ecolera.ecera.gas;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.common.gas.GasFuelDefinition;
import com.ecolera.ecera.common.gas.GasFuelRegistry;
import com.ecolera.ecera.common.gas.GasProcessMachine;
import com.ecolera.ecera.common.gas.GasProcessRecipe;
import com.ecolera.ecera.common.gas.GasProcessRegistry;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.zip.ZipFile;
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
 * Forge datapack reload listener &amp; dual-side startup preloader for
 * {@code data/<ns>/ecera_gas_fuels/*.json} and {@code data/<ns>/ecera_gas_recipes/*.json} with
 * {@code required_mod}/{@code required_mods} and registry-existence pruning.
 */
public final class GasDatapackLoader {

    public static final String GAS_FUELS_FOLDER = "ecera_gas_fuels";
    public static final String GAS_RECIPES_FOLDER = "ecera_gas_recipes";

    private static final Logger LOG = LoggerFactory.getLogger(GasDatapackLoader.class);

    private GasDatapackLoader() {}

    public static void register(IEventBus gameBus) {
        gameBus.addListener(GasDatapackLoader::onAddReloadListeners);
    }

    /**
     * Scans all loaded mods at startup (client and server) for bundled
     * {@code data/<ns>/ecera_gas_{fuels,recipes}/*.json} and applies mod/registry pruning once.
     */
    public static void loadBundledDefaults() {
        Predicate<String> modLoaded = mod -> ModList.get().isLoaded(mod);

        List<GasFuelDefinition> fuels = new ArrayList<>();
        for (var entry : scanAllModDataFolder(GAS_FUELS_FOLDER).entrySet()) {
            try (Reader reader = new StringReader(entry.getValue())) {
                JsonElement root = JsonParser.parseReader(reader);
                if (root.isJsonObject()) {
                    parseGasFuel(entry.getKey(), root.getAsJsonObject()).ifPresent(fuels::add);
                }
            } catch (Exception ex) {
                LOG.warn(
                        "Skipping invalid bundled Ecolera gas fuel entry {}: {}",
                        entry.getKey(),
                        ex.getMessage());
            }
        }
        GasFuelRegistry.DEFAULT.replaceDatapackEntries(
                fuels, modLoaded, GasDatapackLoader::fuelTargetsExist);

        List<GasProcessRecipe> recipes = new ArrayList<>();
        for (var entry : scanAllModDataFolder(GAS_RECIPES_FOLDER).entrySet()) {
            try (Reader reader = new StringReader(entry.getValue())) {
                JsonElement root = JsonParser.parseReader(reader);
                if (root.isJsonObject()) {
                    parseGasProcess(entry.getKey(), root.getAsJsonObject()).ifPresent(recipes::add);
                }
            } catch (Exception ex) {
                LOG.warn(
                        "Skipping invalid bundled Ecolera gas process entry {}: {}",
                        entry.getKey(),
                        ex.getMessage());
            }
        }
        GasProcessRegistry.DEFAULT.replaceDatapackEntries(
                recipes, modLoaded, GasDatapackLoader::processTargetsExist);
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
        GasFuelRegistry.DEFAULT.replaceDatapackEntries(
                fuels, modLoaded, GasDatapackLoader::fuelTargetsExist);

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
        GasProcessRegistry.DEFAULT.replaceDatapackEntries(
                recipes, modLoaded, GasDatapackLoader::processTargetsExist);
    }

    private static boolean fuelTargetsExist(GasFuelDefinition def) {
        return def.fluidId().isEmpty() || EceraBridgePlatform.fluidExists(def.fluidId());
    }

    private static boolean processTargetsExist(GasProcessRecipe recipe) {
        if (!EceraBridgePlatform.fluidExists(recipe.outputFluidId())) {
            return false;
        }
        if (recipe.inputFluidMb() > 0
                && !recipe.inputFluidOrTag().isEmpty()
                && !recipe.isInputFluidTag()
                && !EceraBridgePlatform.fluidExists(recipe.inputFluidOrTag())) {
            return false;
        }
        if (recipe.isExactInputItem() && !EceraBridgePlatform.itemExists(recipe.inputItemOrTag())) {
            return false;
        }
        return true;
    }

    private static Map<String, String> scanAllModDataFolder(String folder) {
        Map<String, String> entries = new LinkedHashMap<>();
        for (var modFileInfo : ModList.get().getModFiles()) {
            var modFile = modFileInfo.getFile();
            try {
                Path dataRoot = modFile.findResource("data");
                if (dataRoot != null && Files.isDirectory(dataRoot)) {
                    scanDataRootPath(dataRoot, folder, entries);
                }
            } catch (Exception ignored) {
            }
            try {
                Path filePath = modFile.getFilePath();
                if (filePath != null && Files.isRegularFile(filePath)) {
                    scanZipDataFolder(filePath, folder, entries);
                } else if (filePath != null && Files.isDirectory(filePath)) {
                    Path dataDir = filePath.resolve("data");
                    if (Files.isDirectory(dataDir)) {
                        scanDataRootPath(dataDir, folder, entries);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return entries;
    }

    private static void scanDataRootPath(Path dataRoot, String folder, Map<String, String> out)
            throws IOException {
        try (var nsStream = Files.list(dataRoot)) {
            for (Path nsDir : nsStream.sorted().toList()) {
                if (!Files.isDirectory(nsDir)) {
                    continue;
                }
                String ns = nsDir.getFileName().toString();
                Path targetDir = nsDir.resolve(folder);
                if (!Files.isDirectory(targetDir)) {
                    continue;
                }
                try (var walk = Files.walk(targetDir)) {
                    for (Path file : walk.sorted().toList()) {
                        if (!Files.isRegularFile(file)) {
                            continue;
                        }
                        String rel = targetDir.relativize(file).toString().replace('\\', '/');
                        if (!rel.endsWith(".json")) {
                            continue;
                        }
                        String id = ns + ":" + rel.substring(0, rel.length() - 5);
                        out.putIfAbsent(id, Files.readString(file, StandardCharsets.UTF_8));
                    }
                }
            }
        }
    }

    private static void scanZipDataFolder(Path zipPath, String folder, Map<String, String> out)
            throws IOException {
        String marker = "/" + folder + "/";
        try (ZipFile zip = new ZipFile(zipPath.toFile())) {
            var it = zip.entries();
            while (it.hasMoreElements()) {
                var entry = it.nextElement();
                if (entry.isDirectory()) {
                    continue;
                }
                String name = entry.getName();
                if (!name.startsWith("data/") || !name.endsWith(".json")) {
                    continue;
                }
                int idx = name.indexOf(marker, 5);
                if (idx <= 5) {
                    continue;
                }
                String ns = name.substring(5, idx);
                if (ns.contains("/")) {
                    continue;
                }
                String rel = name.substring(idx + marker.length(), name.length() - 5);
                if (rel.isEmpty()) {
                    continue;
                }
                String id = ns + ":" + rel;
                if (!out.containsKey(id)) {
                    try (InputStream is = zip.getInputStream(entry)) {
                        out.put(id, new String(is.readAllBytes(), StandardCharsets.UTF_8));
                    }
                }
            }
        }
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
        if (json.has("eu_per_bucket") || json.has("eu_per_tick")) throw new IllegalArgumentException("Legacy gas recipe, convert energy fields to FE");
        int fePerBucket = GsonHelper.getAsInt(json, "fe_per_bucket", 0);
        int fePerTick = GsonHelper.getAsInt(json, "fe_per_tick", 0);
        int furnaceMbPerItem = GsonHelper.getAsInt(json, "furnace_mb_per_item", 0);
        String displayNameKey = GsonHelper.getAsString(json, "display_name_key", "");
        String requiredMod = GsonHelper.getAsString(json, "required_mod", "");
        List<String> requiredMods = parseRequiredMods(json);
        if ((fluidId.isBlank() && fluidTag.isBlank()) || fePerBucket <= 0 || fePerTick <= 0) {
            return Optional.empty();
        }
        return Optional.of(
                new GasFuelDefinition(
                        id,
                        fluidId,
                        fluidTag,
                        fePerBucket,
                        fePerTick,
                        Math.max(0, furnaceMbPerItem),
                        displayNameKey,
                        requiredMod,
                        requiredMods));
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
        if (json.has("eu_cost") || json.has("eu_per_tick")) throw new IllegalArgumentException("Legacy gas recipe, convert energy fields to FE");
        int feCost = GsonHelper.getAsInt(json, "fe_cost", 0);
        int ticks = GsonHelper.getAsInt(json, "ticks", 100);
        int nutritionMult = GsonHelper.getAsInt(json, "nutrition_multiplier_mb", 0);
        String requiredMod = GsonHelper.getAsString(json, "required_mod", "");
        List<String> requiredMods = parseRequiredMods(json);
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
                        Math.max(0, feCost),
                        ticks,
                        Math.max(0, nutritionMult),
                        requiredMod,
                        requiredMods));
    }

    private static List<String> parseRequiredMods(JsonObject json) {
        if (!json.has("required_mods")) {
            return List.of();
        }
        JsonElement el = json.get("required_mods");
        List<String> mods = new ArrayList<>();
        if (el.isJsonPrimitive()) {
            String s = el.getAsString().trim();
            if (!s.isEmpty()) {
                mods.add(s);
            }
        } else if (el.isJsonArray()) {
            JsonArray arr = el.getAsJsonArray();
            for (JsonElement item : arr) {
                if (item.isJsonPrimitive()) {
                    String s = item.getAsString().trim();
                    if (!s.isEmpty()) {
                        mods.add(s);
                    }
                }
            }
        }
        return mods;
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
