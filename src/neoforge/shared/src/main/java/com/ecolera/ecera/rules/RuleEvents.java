package com.ecolera.ecera.rules;

import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** NeoForge world lifecycle and server-side enforcement. */
public final class RuleEvents {
    private RuleEvents() {}

    /** Attach once during mod construction. */
    public static void install(IEventBus modBus, IEventBus gameBus) {
        RuleLoot.install(modBus);
        RuleRegistration.install(modBus, gameBus);
        modBus.addListener(RulePayload::register);
        Runnable market =
                ModList.get().isLoaded("mnera")
                        ? MoneteraGoods.connect("com.monetera.mnera.world.MneraDataLoader")
                        : () -> {};
        gameBus.addListener(
                ServerStartingEvent.class, event -> WorldRules.start(event.getServer()));
        gameBus.addListener(ServerStoppedEvent.class, event -> WorldRules.close(event.getServer()));
        gameBus.addListener(
                OnDatapackSyncEvent.class,
                event -> {
                    if (event.getPlayer() == null) market.run();
                    else
                        PacketDistributor.sendToPlayer(
                                event.getPlayer(), new RulePayload(WorldRules.disabled()));
                });
        gameBus.addListener(
                CommandEvent.class,
                event -> {
                    if (WorldRules.reject(event.getParseResults())) event.setCanceled(true);
                    else if (WorldRules.disabled())
                        MoneteraGoods.afterReloadCommand(event.getParseResults(), market);
                });
        gameBus.addListener(
                EventPriority.HIGHEST,
                PlayerInteractEvent.RightClickBlock.class,
                event -> {
                    if (!WorldRules.disabled()) return;
                    if (WorldRules.hidden(event.getItemStack())
                            || WorldRules.blocked(event.getLevel().getBlockState(event.getPos()))) {
                        event.setCanceled(true);
                    }
                });
        gameBus.addListener(
                BlockEvent.EntityPlaceEvent.class,
                event -> {
                    if (WorldRules.blocked(event.getPlacedBlock())) event.setCanceled(true);
                });
    }
}
