package com.ecolera.ecera.kinetic;

import static com.ecolera.ecera.kinetic.RotorReadout.*;

import com.ecolera.ecera.common.kinetic.KineticMachineTier;
import com.machinera.mhera.gui.AuthoredScreen;
import com.machinera.mhera.gui.PanelCanvas;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/** Native wind and water panel shared by shaft machines and generators with an integral dynamo. */
public abstract class RotorScreen extends AuthoredScreen<AdvancedKineticMenu> {
    private static final String PANEL = "ecera:kinetic_generator";
    private static final String ROTORS = "ecera:kinetic_rotors";
    private static final int PALE = 0xffdef1fa, CYAN = 0xff8de6ee, GOLD = 0xffffce75;
    private static final int[] COLORS = {
        0xffeab579, 0xffff9055, 0xff8dc9ff, 0xff61eece, 0xffda9cff
    };

    protected RotorScreen(AdvancedKineticMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
    }

    private static String number(int value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    private static String decimal(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("gui.ecera.kinetic." + key, args);
    }

    private static Component environment(RotorReadout r) {
        return label(r.water() ? "water" : "wind", number(r.environment()));
    }

    private Component storage(KineticMachineTier tier) {
        return Component.translatable(
                "gui.ecera.solar.storage", number(menu.storedFe()), number(tier.capacityFe()));
    }

    @Override
    protected void paint(PanelCanvas g) {
        var r = menu.readout();
        var tier = r.tier().legacyTier();
        boolean integrated = tier != null && tier.integrated();
        int model = r.tier().badgeVariant();
        int accent = model >= 0 && model < COLORS.length ? COLORS[model] : PALE;
        g.background(PANEL, WIDTH, HEIGHT);
        g.fittedText(title, 108, 7, 160, 0xff283544);

        // The rotor keeps turning in a full integrated machine even though it stores no more FE.
        boolean spinning = menu.currentKu() > 0;
        int frame = spinning ? 1 + Math.floorMod(System.nanoTime() / 110_000_000L, 6) : 0;
        int row = r.water() ? 84 : 0;
        g.blit(ROTORS, 13, 26, 0, row, 70, 66);
        g.blit(
                ROTORS,
                27,
                r.water() ? 38 : 31,
                72 + 42 * (frame % 4),
                row + 42 * (frame / 4),
                42,
                42);
        for (int x : new int[] {9, 193}) {
            for (int i = 0; i < 3; i++) g.fill(x + 2 + 4 * i, 10, x + 5 + 4 * i, 11, accent);
        }
        g.blit(PANEL, 94, 28, 220, r.tier().badgeY(), 14, 12);
        Component badge =
                tier == null || tier == KineticMachineTier.STANDARD
                        ? Component.literal(r.tier().id())
                        : label("tier." + tier.id());
        g.fittedText(badge, 155, 30, 88, accent);
        g.fill(ROTOR_X, ROTOR_Y - 3, ROTOR_X + 16, ROTOR_Y - 2, accent);

        boolean installed = menu.getSlot(0).hasItem();
        String life = installed ? decimal(r.life()) + "%" : "–";
        g.fittedText(label("life", life), 161, 49, 82, PALE);
        if (installed && r.life() > 0) {
            int width = Math.max(1, (int) Math.min(80, r.life() * .8));
            int v = r.life() > 50 ? 222 : r.life() > 20 ? 230 : 238;
            g.blit(PANEL, 121, 61, 0, v, width, 5);
        }

        Component power =
                integrated
                        ? label("generation", number(r.generation()))
                        : label("available", number(menu.currentKu()));
        g.blit(PANEL, 93, 77, 220, integrated ? 164 : 150, 12, 12);
        g.fittedText(power, 154, 79, 92, integrated ? GOLD : CYAN);

        boolean online = r.state() == State.RUNNING;
        Component state = online ? environment(r) : label(r.state().message);
        if (online && !spinning) state = label("idle");
        if (online && integrated && r.generation() == 0 && menu.storedFe() == tier.capacityFe())
            state = label("full");
        int ink =
                switch (r.state()) {
                    case OVERWIND, OBSTRUCTED -> 0xffff976d;
                    case NO_ROTOR -> PALE;
                    default -> CYAN;
                };
        g.blit(PANEL, 17, 95, 220, online && spinning ? 122 : 136, 12, 12);
        g.fittedText(state, 115, 97, 163, ink);
        if (integrated) {
            g.fittedText(storage(tier), 108, 112, 182, PALE);
            g.blit(PANEL, 18, 122, 0, 246, ENERGY_WIDTH, 4);
            int width = menu.energyWidth();
            if (width > 0) g.blit(PANEL, 18, 122, 0, 252, width, 4);
        } else {
            g.fittedText(
                    label("tuning", r.outputPercent(), r.wearPercent()), 108, 115, 178, accent);
        }
    }

    @Override
    protected Component tooltipAt(int x, int y) {
        var r = menu.readout();
        var tier = r.tier().legacyTier();
        if (x >= 90 && x < 204 && y >= 26 && y < 42)
            return Component.translatable(r.tier().tooltipKey());
        if (x >= 118 && x < 204 && y >= 46 && y < 69 && menu.getSlot(0).hasItem()) {
            var tip =
                    Component.translatable(
                            "gui.ecera.kinetic.rotor_life", decimal(r.life()), decimal(r.hours()));
            if (r.maximum() > 0)
                tip.append("  " + number(r.remaining()) + " / " + number(r.maximum()));
            return tip;
        }
        if (x >= 12 && x < 204 && y >= 110 && y < 128 && tier != null && tier.integrated())
            return storage(tier);
        if (x >= 12 && x < 204 && y >= 94 && y < 109 && menu.currentKu() > 0) return environment(r);
        return null;
    }
}
