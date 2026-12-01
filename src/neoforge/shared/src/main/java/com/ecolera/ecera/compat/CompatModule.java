package com.ecolera.ecera.compat;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.InterModEnqueueEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Optional mod compatibility entry point for Ecolera ({@code ecera}).
 *
 * <p>Automatically discovered and invoked by {@link com.ecolera.ecera.Ecolera}. This class never
 * imports or directly links any third-party mod API (JEI, EMI, Jade, WTHIT, or The One Probe) so
 * Ecolera runs cleanly alongside Machinera with zero optional mods installed.
 *
 * <ul>
 *   <li>JEI ({@code @JeiPlugin}), EMI ({@code @EmiEntrypoint}), Jade ({@code @WailaPlugin}), and
 *       WTHIT ({@code wthit_plugins.json}) discover their dedicated plugin classes solely when
 *       those mods are present.
 *   <li>The One Probe is wired via {@link InterModEnqueueEvent} strictly behind a {@link
 *       ModList#isLoaded(String)} guard for {@code "theoneprobe"}.
 * </ul>
 */
public final class CompatModule {

    private static final Logger LOG = LoggerFactory.getLogger(CompatModule.class);

    private static volatile boolean installed;

    private CompatModule() {}

    /** Installs optional compatibility hooks without loading absent mod APIs. */
    public static synchronized void install(
            IEventBus modBus, IEventBus gameBus, ModContainer container, Dist dist) {
        if (installed) {
            return;
        }
        installed = true;

        modBus.addListener(InterModEnqueueEvent.class, CompatModule::onInterModEnqueue);

        var mods = ModList.get();
        boolean jei = mods.isLoaded("jei");
        boolean emi = mods.isLoaded("emi");
        boolean jade = mods.isLoaded("jade");
        boolean wthit = mods.isLoaded("wthit");
        boolean top = mods.isLoaded("theoneprobe");
        LOG.info(
                "Ecolera optional compat detected: jei={}, emi={}, jade={}, wthit={}, theoneprobe={}",
                jei,
                emi,
                jade,
                wthit,
                top);
    }

    private static void onInterModEnqueue(InterModEnqueueEvent event) {
        if (ModList.get().isLoaded("theoneprobe")) {
            TopCompat.enqueue();
        }
    }
}
