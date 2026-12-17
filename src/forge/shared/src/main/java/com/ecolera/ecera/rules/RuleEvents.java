package com.ecolera.ecera.rules;

import com.ecolera.ecera.network.EceraNetwork;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/** Forge world lifecycle and server-side enforcement. */
public final class RuleEvents {
    private RuleEvents() {}

    /** Attach once during mod construction. */
    public static void install(IEventBus modBus, IEventBus gameBus) {
        RuleLoot.install(modBus);
        modBus.addListener(
                (FMLCommonSetupEvent event) -> event.enqueueWork(RulePlatform::register));
        Runnable market =
                ModList.get().isLoaded("mnera")
                        ? MoneteraGoods.connect("com.monetera.mnera.forge.data.MneraRuntimeData")
                        : () -> {};
        gameBus.addListener((ServerStartingEvent event) -> WorldRules.start(event.getServer()));
        gameBus.addListener((ServerStoppedEvent event) -> WorldRules.close(event.getServer()));
        gameBus.addListener(
                (OnDatapackSyncEvent event) -> {
                    if (event.getPlayer() == null) market.run();
                    else EceraNetwork.syncRule(event.getPlayer());
                });
        gameBus.addListener(
                (CommandEvent event) -> {
                    if (WorldRules.reject(event.getParseResults())) event.setCanceled(true);
                    else if (WorldRules.disabled())
                        MoneteraGoods.afterReloadCommand(event.getParseResults(), market);
                });
        gameBus.addListener(
                EventPriority.HIGHEST,
                (PlayerInteractEvent.RightClickBlock event) -> {
                    if (!WorldRules.disabled()) return;
                    if (WorldRules.hidden(event.getItemStack())
                            || WorldRules.blocked(event.getLevel().getBlockState(event.getPos()))) {
                        event.setCanceled(true);
                    }
                });
        gameBus.addListener(
                (BlockEvent.EntityPlaceEvent event) -> {
                    if (WorldRules.blocked(event.getPlacedBlock())) event.setCanceled(true);
                });
    }
}
