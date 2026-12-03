package com.ecolera.ecera;

import com.ecolera.ecera.bridge.EceraExternalRecipes;
import com.ecolera.ecera.bridge.EceraWrenchHelper;
import com.ecolera.ecera.client.EceraClientSetup;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.EceraChemicalRecipes;
import com.ecolera.ecera.compat.EceraTopCompat;
import com.machinera.mhera.content.ChemicalReactionRecipe;
import com.machinera.mhera.content.ChemicalReactionRecipes;
import com.ecolera.ecera.config.EceraConfig;
import com.ecolera.ecera.config.SolarConfigRecipeCondition;
import com.ecolera.ecera.gas.GasRegistry;
import com.ecolera.ecera.giant.GiantRegistry;
import com.ecolera.ecera.network.EceraNetwork;
import com.ecolera.ecera.registry.EceraRegistries;
import com.ecolera.ecera.solar.SolarHelmetItem;
import com.ecolera.ecera.solar.SolarKineticRegistry;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.event.lifecycle.InterModEnqueueEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Forge 1.19.2 entry point for Ecolera ({@code ecera}). */
@Mod(Ecolera.MOD_ID)
public final class Ecolera {

    /** Canonical Ecolera mod identifier and resource namespace. */
    public static final String MOD_ID = "ecera";

    private static final Logger LOG = LoggerFactory.getLogger(Ecolera.class);

    /** Shared Ecolera creative mode tab populated by all Ecolera items and blocks. */
    public static final CreativeModeTab TAB =
            new CreativeModeTab(MOD_ID) {
                @Override
                public ItemStack makeIcon() {
                    return new ItemStack(SolarKineticRegistry.ULTIMATE_HYBRID_SOLAR_PANEL.get());
                }
            };

    public Ecolera() {
        EceraConfig.register();
        registerDefaultIc2Bridges();

        // Trigger static registry declarations across all 6 gameplay modules.
        SolarKineticRegistry.bootstrap();
        GiantRegistry.bootstrap();
        GasRegistry.bootstrap();

        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        EceraRegistries.registerAll(modBus);
        modBus.addListener(this::onRegisterEvent);
        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onInterModEnqueue);

        IEventBus gameBus = MinecraftForge.EVENT_BUS;
        gameBus.addListener(this::onPlayerLoggedOut);
        gameBus.addListener(EventPriority.LOW, this::onRightClickBlock);

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> EceraClientSetup.register(modBus));

        LOG.info("Initialized Ecolera (Forge 1.19.2)");
    }

    private void onRegisterEvent(RegisterEvent event) {
        if (event.getRegistryKey().equals(ForgeRegistries.Keys.RECIPE_SERIALIZERS)) {
            CraftingHelper.register(SolarConfigRecipeCondition.Serializer.INSTANCE);
        }
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(EceraNetwork::register);
    }

    private void onInterModEnqueue(InterModEnqueueEvent event) {
        if (ModList.get().isLoaded("theoneprobe")) {
            EceraTopCompat.enqueueImc();
        }
    }

    private void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        SolarHelmetItem.clearPlayerEngine(event.getEntity().getUUID());
    }

    private void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || event.getUseBlock() == Event.Result.DENY) {
            return;
        }
        var level = event.getLevel();
        var pos = event.getPos();
        var state = level.getBlockState(pos);
        if (!EceraWrenchHelper.isEceraWrenchTarget(state.getBlock())) {
            return;
        }
        if (EceraWrenchHelper.tryHandleThirdPartyWrench(
                state.getBlock(),
                state,
                level,
                pos,
                event.getEntity(),
                event.getHand(),
                event.getFace())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        }
    }

    private static void registerDefaultIc2Bridges() {
        // 1. Named 1000 mB fluid cells bridged into Machinera CellFamily & CellItem & TransportPlatform.
        // Biogas cells reuse mhera:biogas_cell natively.
        EceraExternalRecipes.registerNamedCell(
                true, "ecera:basic_culture_medium_cell", "ecera:culture_medium");
        EceraExternalRecipes.registerNamedCell(false, "ecera:water_gas_cell", "ecera:water_gas");
        EceraExternalRecipes.registerNamedCell(false, "ecera:natural_gas_cell", "ecera:natural_gas");
        EceraExternalRecipes.registerNamedCell(
                false, "ecera:culture_medium_cell", "ecera:culture_medium");

        // 2. Methane ice canning bottle recipe (mhera:canner mode 0 / solid_canner / classic_canner).
        EceraExternalRecipes.registerCanningBottle(
                "mhera:fluid_cell", 1, "ecera:methane_ice_cluster", 3, "ecera:natural_gas_cell", 1);

        // 3. ASP 2 compressor recipes via #forge: common tags (Iridium -> ecera:iridium_ingot; Uranium -> mhera:uranium_ingot).
        EceraExternalRecipes.registerCompressor("#forge:ores/iridium", 1, "ecera:iridium_ingot", 1);
        EceraExternalRecipes.registerCompressor(
                "#forge:raw_materials/iridium", 1, "ecera:iridium_ingot", 1);
        EceraExternalRecipes.registerCompressor(
                "#forge:ores/uranium", 1, EceraIds.MHERA_URANIUM_INGOT, 1);
        EceraExternalRecipes.registerCompressor(
                "#forge:raw_materials/uranium", 1, EceraIds.MHERA_URANIUM_INGOT, 1);
        EceraExternalRecipes.registerCompressor(
                "#forge:crushed_raw_materials/uranium", 1, EceraIds.MHERA_URANIUM_INGOT, 1);
        EceraExternalRecipes.registerCompressor(
                "#forge:purified_ores/uranium", 1, EceraIds.MHERA_URANIUM_INGOT, 1);
        EceraExternalRecipes.registerCompressor(
                "#forge:dusts/uranium", 1, EceraIds.MHERA_URANIUM_INGOT, 1);
        EceraExternalRecipes.registerCompressor("mhera:uranium", 1, EceraIds.MHERA_URANIUM_INGOT, 1);

        // 4. ASP 2 metal former extruding recipe (Reinforced Iridium Plate mhera:iridium -> ecera:iridium_ingot).
        EceraExternalRecipes.registerExtruder("mhera:iridium", 1, "ecera:iridium_ingot", 1);

        // 5. Chemical Reaction Pool addon recipes (client/JEI/EMI defaults; overridable by data/ecera/chemical_reaction/*.json).
        registerChemicalPoolRecipes(true);
    }

    private static void registerChemicalPoolRecipes(boolean forgeTags) {
        var recipes =
                EceraChemicalRecipes.all(forgeTags).stream()
                        .map(
                                spec ->
                                        new ChemicalReactionRecipe(
                                                spec.id(),
                                                spec.fluidInputs().stream()
                                                        .map(
                                                                f ->
                                                                        new ChemicalReactionRecipe
                                                                                .FluidAmount(
                                                                                f.fluidId(),
                                                                                f.amountMb()))
                                                        .toList(),
                                                spec.itemInputs().stream()
                                                        .map(
                                                                i ->
                                                                        new ChemicalReactionRecipe
                                                                                .ItemIngredient(
                                                                                i.idOrTag(),
                                                                                i.count()))
                                                        .toList(),
                                                spec.fluidOutputs().stream()
                                                        .map(
                                                                f ->
                                                                        new ChemicalReactionRecipe
                                                                                .FluidAmount(
                                                                                f.fluidId(),
                                                                                f.amountMb()))
                                                        .toList(),
                                                spec.itemOutputs().stream()
                                                        .map(
                                                                o ->
                                                                        new ChemicalReactionRecipe
                                                                                .ItemOutput(
                                                                                o.itemId(),
                                                                                o.count()))
                                                        .toList(),
                                                spec.duration(),
                                                spec.energyPerTick()))
                        .toList();
        ChemicalReactionRecipes.registerAddon(recipes);
    }
}
