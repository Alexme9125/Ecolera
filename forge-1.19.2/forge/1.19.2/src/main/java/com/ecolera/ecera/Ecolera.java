package com.ecolera.ecera;

import com.ecolera.ecera.api.EceraApi;
import com.ecolera.ecera.bridge.EceraMachineraExtension;
import com.ecolera.ecera.bridge.EceraWrenchHelper;
import com.ecolera.ecera.client.EceraClientSetup;
import com.ecolera.ecera.compat.EceraTopCompat;
import com.ecolera.ecera.config.EceraConfig;
import com.ecolera.ecera.config.SolarConfigRecipeCondition;
import com.ecolera.ecera.gas.GasDatapackLoader;
import com.ecolera.ecera.gas.GasRegistry;
import com.ecolera.ecera.giant.GiantRegistry;
import com.ecolera.ecera.network.EceraNetwork;
import com.ecolera.ecera.registry.EceraRegistries;
import com.ecolera.ecera.solar.SolarHelmetItem;
import com.ecolera.ecera.solar.SolarKineticRegistry;
import java.util.ServiceLoader;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import net.minecraft.core.NonNullList;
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

/** Forge 1.19.2 entry point for Ecolera ({@code ecera}). */
@Mod(Ecolera.MOD_ID)
public final class Ecolera {

    /** Canonical Ecolera mod identifier and resource namespace. */
    public static final String MOD_ID = "ecera";

    private static final Logger LOG = LoggerFactory.getLogger(Ecolera.class);

    private static final CopyOnWriteArrayList<Supplier<ItemStack>> TAB_EXTRA_ITEMS =
            new CopyOnWriteArrayList<>();

    /** Shared Ecolera creative mode tab populated by all Ecolera items and blocks. */
    public static final CreativeModeTab TAB =
            new CreativeModeTab(MOD_ID) {
                @Override
                public ItemStack makeIcon() {
                    return new ItemStack(SolarKineticRegistry.ULTIMATE_HYBRID_SOLAR_PANEL.get());
                }

                @Override
                public void fillItemList(NonNullList<ItemStack> items) {
                    super.fillItemList(items);
                    for (Supplier<ItemStack> supplier : TAB_EXTRA_ITEMS) {
                        ItemStack extra = supplier.get();
                        if (extra != null
                                && !extra.isEmpty()
                                && items.stream()
                                        .noneMatch(e -> ItemStack.isSameItemSameTags(e, extra))) {
                            items.add(extra);
                        }
                    }
                }
            };

    /** Appends an addon item or block stack to the shared {@code ecera} Creative Mode Tab. */
    public static void addCreativeTabItem(Supplier<ItemStack> stackSupplier) {
        if (stackSupplier != null) {
            TAB_EXTRA_ITEMS.add(stackSupplier);
        }
    }

    /** Extension interface for feature or addon modules loaded via {@link ServiceLoader} on Forge 1.19.2. */
    public interface EceraModule {
        void install(IEventBus modBus, IEventBus gameBus, ModContainer container, Dist dist);
    }

    public Ecolera() {
        EceraConfig.register();
        EceraApi.discoverExtensions(Ecolera.class.getClassLoader());
        EceraMachineraExtension.ensureRegistered();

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
        GasDatapackLoader.register(gameBus);

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> EceraClientSetup.register(modBus));
        installServiceModules(
                modBus,
                gameBus,
                ModLoadingContext.get().getActiveContainer(),
                FMLEnvironment.dist);

        LOG.info("Initialized Ecolera (Forge 1.19.2)");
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
}
