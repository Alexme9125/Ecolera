package com.ecolera.ecera;

import com.ecolera.ecera.api.EceraApi;
import com.ecolera.ecera.bridge.EceraMachineraExtension;
import com.ecolera.ecera.bridge.EceraWrenchHelper;
import com.ecolera.ecera.bridge.ForgeCompat;
import com.ecolera.ecera.client.EceraClientSetup;
import com.ecolera.ecera.compat.EceraTopCompat;
import com.ecolera.ecera.config.EceraConfig;
import com.ecolera.ecera.config.SolarConfigRecipeCondition;
import com.ecolera.ecera.gas.GasDatapackLoader;
import com.ecolera.ecera.gas.GasRegistry;
import com.ecolera.ecera.giant.GiantRegistry;
import com.ecolera.ecera.network.EceraNetwork;
import com.ecolera.ecera.registry.EceraRegistries;
import com.ecolera.ecera.rules.RuleEvents;
import com.ecolera.ecera.solar.EceraElectricalTooltips;
import com.ecolera.ecera.solar.SolarHelmetItem;
import com.ecolera.ecera.solar.SolarKineticRegistry;
import java.util.List;
import java.util.ServiceLoader;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import net.minecraft.world.InteractionResult;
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
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.event.lifecycle.InterModEnqueueEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Forge entry point for Ecolera ({@code ecera}). */
@Mod(Ecolera.MOD_ID)
public final class Ecolera {

    /** Canonical Ecolera mod identifier and resource namespace. */
    public static final String MOD_ID = "ecera";

    private static final Logger LOG = LoggerFactory.getLogger(Ecolera.class);

    private static final CopyOnWriteArrayList<Supplier<ItemStack>> TAB_EXTRA_ITEMS =
            new CopyOnWriteArrayList<>();

    /** Appends an addon item or block stack to the shared {@code ecera} Creative Mode Tab. */
    public static void addCreativeTabItem(Supplier<ItemStack> stackSupplier) {
        if (stackSupplier != null) {
            TAB_EXTRA_ITEMS.add(stackSupplier);
        }
    }

    /** Returns live addon stack suppliers registered via {@link #addCreativeTabItem}. */
    public static List<Supplier<ItemStack>> extraCreativeTabItems() {
        return TAB_EXTRA_ITEMS;
    }

    /** Extension interface for feature or addon modules loaded via {@link ServiceLoader} on Forge. */
    public interface EceraModule {
        void install(IEventBus modBus, IEventBus gameBus, ModContainer container, Dist dist);
    }

    public Ecolera() {
        EceraConfig.register();
        EceraApi.discoverExtensions(Ecolera.class.getClassLoader());
        EceraMachineraExtension.ensureRegistered();

        // Trigger static registry declarations across all 6 gameplay modules.
        SolarKineticRegistry.bootstrap();
        com.ecolera.ecera.fusion.FusionRegistry.bootstrap();
        com.ecolera.ecera.dynamo.DynamoRegistry.bootstrap();
        com.ecolera.ecera.storage.StorageRegistry.bootstrap();
        GiantRegistry.bootstrap();
        GasRegistry.bootstrap();

        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        EceraRegistries.registerAll(modBus);
        modBus.addListener(this::onRegisterEvent);
        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onInterModEnqueue);

        IEventBus gameBus = MinecraftForge.EVENT_BUS;
        RuleEvents.install(modBus, gameBus);
        gameBus.addListener(this::onPlayerLoggedOut);
        gameBus.addListener(EventPriority.LOW, this::onRightClickBlock);
        gameBus.addListener(EceraElectricalTooltips::onItemTooltip);
        GasDatapackLoader.register(gameBus);

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> EceraClientSetup.register(modBus));
        installServiceModules(
                modBus,
                gameBus,
                ModLoadingContext.get().getActiveContainer(),
                FMLEnvironment.dist);

        LOG.info("Initialized Ecolera ({})", ForgeCompat.TARGET_LABEL);
    }

    private static void installServiceModules(
            IEventBus modBus, IEventBus gameBus, ModContainer container, Dist dist) {
        for (var module : ServiceLoader.load(EceraModule.class, Ecolera.class.getClassLoader())) {
            module.install(modBus, gameBus, container, dist);
            LOG.info("Installed Ecolera service module {}", module.getClass().getName());
        }
    }

    private void onRegisterEvent(RegisterEvent event) {
        if (event.getRegistryKey().equals(ForgeRegistries.Keys.RECIPE_SERIALIZERS)) {
            CraftingHelper.register(SolarConfigRecipeCondition.Serializer.INSTANCE);
        }
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(
                () -> {
                    EceraNetwork.register();
                    GasDatapackLoader.loadBundledDefaults();
                });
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
}
