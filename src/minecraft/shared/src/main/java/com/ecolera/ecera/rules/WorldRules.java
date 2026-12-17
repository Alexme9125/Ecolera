package com.ecolera.ecera.rules;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.common.config.ImaginaryGameplay;
import com.machinera.mhera.power.FeNetwork;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.LoggerFactory;

/** One immutable decision per server session, plus a read-only mirror for remote clients. */
public final class WorldRules {
    private record Session(MinecraftServer server, boolean disabled) {}

    private static volatile Session session;
    private static volatile boolean remoteDisabled;

    private WorldRules() {}

    private static void open(MinecraftServer server) {
        boolean choice = RulePlatform.read(server);
        var root = server.getWorldPath(LevelResource.ROOT);
        try {
            choice = ImaginaryGameplay.load(root, choice);
        } catch (IOException failure) {
            LoggerFactory.getLogger(WorldRules.class)
                    .warn(
                            "Keeping saved game rule {} for {} because {} could not be read or created",
                            choice,
                            root,
                            ImaginaryGameplay.FILE,
                            failure);
        }
        session = new Session(server, choice);
        RulePlatform.set(server, choice);
    }

    static void start(MinecraftServer server) {
        open(server);
        // Initial data packs were parsed before the server had a save path or a game rule.
        // Re-evaluate their conditions before the first login, never on every player join.
        if (disabled()) {
            for (var level : server.getAllLevels()) FeNetwork.of(level).invalidate();
            var reload = server.reloadResources(server.getPackRepository().getSelectedIds());
            server.managedBlock(reload::isDone);
            reload.join();
        }
    }

    static void close(MinecraftServer server) {
        if (owns(server)) session = null;
    }

    static boolean owns(MinecraftServer server) {
        var current = session;
        return current != null && current.server == server;
    }

    /** The local server always takes precedence over an incoming client packet. */
    public static boolean disabled() {
        var current = session;
        return current != null ? current.disabled : remoteDisabled;
    }

    /** Receives the server's flag on login and clears it on disconnect. */
    public static void syncClient(boolean disabled) {
        remoteDisabled = disabled;
    }

    // Load only after registration. Machine ticks test item identity without making stacks.
    private static final class Content {
        static final Set<Item> ITEMS =
                ImaginaryGameplay.IDS.stream()
                        .map(EceraBridgePlatform::findItem)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toUnmodifiableSet());
    }

    /** Filters item stacks without affecting other namespaces or similarly named equipment. */
    public static boolean hidden(ItemStack stack) {
        return disabled() && !stack.isEmpty() && Content.ITEMS.contains(stack.getItem());
    }

    /** A machine already present in an older world must not operate while it is disabled. */
    public static boolean blocked(BlockState state) {
        return disabled() && Content.ITEMS.contains(state.getBlock().asItem());
    }

    /** Hidden vanilla ingredients for the active JEI session. */
    public static List<ItemStack> hiddenStacks() {
        if (!disabled()) return List.of();
        return Content.ITEMS.stream().map(ItemStack::new).toList();
    }

    /** Reject setters (including execute redirects) while keeping rule queries available. */
    static boolean reject(ParseResults<CommandSourceStack> parsed) {
        String input = parsed.getReader().getString();
        for (var ctx = parsed.getContext(); ctx != null; ctx = ctx.getChild()) {
            var nodes = ctx.getNodes();
            if (nodes.isEmpty()) continue;
            String command = nodes.get(0).getNode().getName();
            if (command.startsWith("minecraft:")) command = command.substring(10);
            if ("gamerule".equals(command)
                    && nodes.size() >= 3
                    && RulePlatform.NAME.equals(nodes.get(1).getRange().get(input))) {
                parsed.getContext()
                        .getSource()
                        .sendFailure(Component.translatable("commands.ecera.creation_only"));
                return true;
            }
            if (!disabled()) continue;
            if (!"give".equals(command)
                    && !"setblock".equals(command)
                    && !"fill".equals(command)
                    && !"item".equals(command)) continue;
            for (var parsedNode : nodes) {
                if (parsedNode.getNode() instanceof LiteralCommandNode<?>) continue;
                String arg = parsedNode.getRange().get(input);
                if (!arg.startsWith("ecera:")) continue;
                int end = 0;
                while (end < arg.length() && arg.charAt(end) != '[' && arg.charAt(end) != '{')
                    end++;
                if (ImaginaryGameplay.IDS.contains(arg.substring(0, end))) {
                    parsed.getContext()
                            .getSource()
                            .sendFailure(
                                    Component.translatable("commands.ecera.imaginary_disabled"));
                    return true;
                }
            }
        }
        return false;
    }
}
