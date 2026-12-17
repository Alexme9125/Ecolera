package com.ecolera.ecera.rules;

import net.minecraft.client.gui.screens.options.InWorldGameRulesScreen;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Keep the toggle out of the in-world editor, including when its search results are rebuilt. */
public final class RuleClient {
    private RuleClient() {}

    /** Track the editor only on its own thread. Server-side rule visitors must still run. */
    public static void install(IEventBus gameBus) {
        gameBus.addListener(
                ScreenEvent.Init.Pre.class,
                event -> {
                    if (event.getScreen() instanceof InWorldGameRulesScreen) {
                        RulePlatform.editorThread = Thread.currentThread();
                    }
                });
        gameBus.addListener(
                ScreenEvent.Closing.class,
                event -> {
                    if (event.getScreen() instanceof InWorldGameRulesScreen)
                        RulePlatform.editorThread = null;
                });
    }
}
