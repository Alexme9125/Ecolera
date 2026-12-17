package com.ecolera.ecera.fusion;

import static com.ecolera.ecera.common.fusion.FusionPlant.*;
import static com.ecolera.ecera.fusion.FusionMenu.*;

import com.ecolera.ecera.common.fusion.FusionKind;
import com.machinera.mhera.gui.AuthoredScreen;
import com.machinera.mhera.gui.PanelCanvas;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/** Plasma display and three interactive reservoir readouts. */
public final class FusionScreen extends AuthoredScreen<FusionMenu> {
    private static final int PALE = 0xffdcf4ff,
            CYAN = 0xff73ecfc,
            GOLD = 0xffffc477,
            MUTED = 0xff90afc6;

    public FusionScreen(FusionMenu m, Inventory inv, Component title) {
        super(m, inv, title, 250, 246);
    }

    private static Component text(String key) {
        return Component.translatable("gui.ecera.fusion." + key);
    }

    private static String num(int n) {
        return String.format(Locale.ROOT, "%,d", n);
    }

    private boolean reactor() {
        return menu.get(KIND) == FusionKind.CORE.ordinal();
    }

    private boolean turbine() {
        return menu.get(KIND) == FusionKind.TURBINE.ordinal();
    }

    private boolean high() {
        return menu.get(HIGH) != 0;
    }

    private int phase() {
        return menu.get(STAGE);
    }

    private int accent() {
        return high() ? GOLD : CYAN;
    }

    @Override
    protected void paint(PanelCanvas g) {
        paint(g, -1, -1);
    }

    @Override
    protected void paint(PanelCanvas g, int mx, int my) {
        if (turbine()) {
            paintTurbine(g, actionAt(mx, my, 0));
            return;
        }
        g.background("ecera:fusion_plant", 250, 246);
        int rate = menu.get(RATE);
        int state = reactor() ? phase() : rate == 0 ? 0 : 2;
        g.fittedText(title, 91, 8, 153, PALE);
        g.fittedText(text("phase" + state), 206, 8, 62, state == 3 ? GOLD : CYAN);
        int hover = actionAt(mx, my, 0);
        tank(g, 0, 9, 24, reactor() ? "fuel" : "intake", GOLD, hover);
        if (reactor()) tank(g, 1, 9, 64, "water", CYAN, hover);
        else {
            g.fittedText(text("ceiling"), 43, 70, 60, MUTED);
            g.fittedText(Component.literal("65,536 HU/t"), 43, 84, 60, PALE);
        }
        tank(g, 2, 173, 24, "output", CYAN, hover);
        g.fittedText(text("flow"), 207, 69, 60, MUTED);
        g.fittedText(Component.literal(num(rate)), 207, 80, 61, PALE);
        g.fittedText(Component.literal(reactor() ? "mB/t" : "HU/t"), 207, 90, 61, CYAN);
        field(g, state);
        int value = reactor() ? menu.get(ENERGY) : rate;
        int max = reactor() ? CAPACITY : 65536;
        g.fittedText(
                Component.literal(num(value) + " / " + num(max) + (reactor() ? " FE" : " HU/t")),
                125,
                106,
                213,
                PALE);
        bar(g, 14, 118, 222, 4, value, max, CYAN);
        if (reactor()) {
            throttle(g, hover);
            button(
                    g,
                    9,
                    0,
                    phase() != 0 ? "stop" : "ignite",
                    phase() == 0 ? GOLD : 0xffff8686,
                    hover,
                    phase() != 0 || menu.get(REASON) == 0 && menu.get(EXPORT) == 0);
            button(
                    g,
                    88,
                    1,
                    high() ? "super" : "steam",
                    accent(),
                    hover,
                    phase() == 0 && menu.get(VOLUME + 2) == 0);
            button(
                    g,
                    167,
                    2,
                    menu.get(EXPORT) == 0 ? "charge" : "return",
                    CYAN,
                    hover,
                    phase() == 0);
        } else {
            g.fittedText(text("thermal"), 125, 135, 215, PALE);
        }
    }

    private static final String ROTORS = "ecera:kinetic_rotors";
    private static final int TANK_Y = 25, TANK_W = 68, TANK_H = 78;
    private static final int IN_X = 12, OUT_X = 170;

    private void paintTurbine(PanelCanvas g, int hover) {
        int ku = menu.get(RATE);
        g.background("ecera:steam_turbine", 250, 246);
        g.fittedText(title, 125, 7, 186, 0xff283544);
        int frame = ku > 0 ? 1 + Math.floorMod(System.nanoTime() / 80_000_000L, 6) : 0;
        g.blit(ROTORS, 103, 39, 44 * (frame % 5), 168 + 44 * (frame / 5), 44, 44);
        g.fittedText(text(ku > 0 ? "phase2" : "phase0"), 125, 93, 76, ku > 0 ? CYAN : MUTED);
        turbineTank(g, 0, IN_X, hover);
        turbineTank(g, 2, OUT_X, hover);
        g.fittedText(
                Component.translatable("gui.ecera.kinetic.output", num(ku)), 68, 110, 100, CYAN);
        g.fittedText(
                Component.translatable("gui.ecera.kinetic.rated", num(TURBINE_LIMIT)),
                182,
                110,
                100,
                PALE);
        if (ku > 0)
            g.blit(
                    "ecera:steam_turbine",
                    17,
                    124,
                    0,
                    248,
                    Math.max(1, (int) (216L * ku / TURBINE_LIMIT)),
                    6);
        g.fittedText(text("shaft"), 125, 136, 210, MUTED);
    }

    private void turbineTank(PanelCanvas g, int slot, int x, int hover) {
        int code = menu.get(ID + slot), n = menu.get(VOLUME + slot), limit = menu.get(LIMIT + slot);
        int cx = x + TANK_W / 2;
        var name =
                code == 0
                        ? text(slot == 0 ? "intake" : "output")
                        : Component.translatable("fluid.mhera." + id(code).substring(6));
        g.fittedText(name, cx, 29, 62, slot == 0 ? GOLD : CYAN);
        g.fittedText(Component.literal(num(n) + " mB"), cx, 92, 62, PALE);
        if (n > 0 && limit > 0) {
            int h = (int) Math.min(42, Math.max(1, 42L * n / limit));
            int u = slot == 2 ? 132 : code == SUPER ? 114 : 96;
            g.blit(ROTORS, cx - 8, 86 - h, u, 254 - h, 16, h);
        }
        g.blit(ROTORS, cx - 8, 44, 150, 212, 16, 42);
        if (hover == SWAP + slot) g.fill(x, TANK_Y, x + TANK_W, TANK_Y + TANK_H, 0x263acbe8);
    }

    private void throttle(PanelCanvas g, int hover) {
        int percent = menu.get(BURN);
        g.fill(209, 157, 243, 238, 0xff081323);
        g.fittedText(text("burn"), 226, 158, 31, MUTED);
        for (int i = 0; i < 5; i++) {
            int target = 100 - i * 20, y = 169 + i * 14;
            boolean selected = percent == target, over = hover == THROTTLE + i;
            int color = selected ? GOLD : over ? CYAN : 0xff33536c;
            g.fill(211, y, 241, y + 12, color);
            g.fill(212, y + 1, 240, y + 11, selected ? 0xff493322 : over ? 0xff1b4761 : 0xff10253c);
            g.fittedText(
                    Component.literal(target + "%"),
                    226,
                    y + 2,
                    28,
                    selected || over ? color : PALE);
        }
        g.fill(7, 157, 40, 238, 0xff081323);
        g.fittedText(text("dose"), 23, 158, 30, MUTED);
        for (int i = 0; i < 5; i++) {
            int y = 204 - 8 * i;
            g.fill(11, y, 36, y + 5, i * 20 < percent ? GOLD : 0xff264254);
        }
        g.fittedText(
                Component.literal(String.format(Locale.ROOT, "%.1f", percent / 100.0)),
                23,
                214,
                30,
                PALE);
        g.fittedText(Component.literal("mB/s"), 23, 226, 30, MUTED);
    }

    private void field(PanelCanvas g, int state) {
        double t = System.nanoTime() * 1.e-9;
        boolean running = state == 2, arming = state == 1;
        double speed = running ? reactor() ? .7 + .02 * menu.get(BURN) : 2.7 : arming ? 1.7 : .34;
        int col = state == 0 ? 0xff547c98 : state == 3 ? GOLD : CYAN;
        for (int ring = 0; ring < 3; ring++) {
            int count = ring == 0 ? 72 : 44;
            for (int i = 0; i < count; i++) {
                double a = i * 2 * Math.PI / count + (ring == 1 ? -1 : 1) * t * speed;
                if (i % 11 < 2) continue;
                double r = ring == 0 ? 29 : 23;
                double x = Math.cos(a) * r, y = Math.sin(a) * r * (ring == 0 ? 1 : .40);
                double turn = ring == 0 ? 0 : ring == 1 ? .73 : -.73;
                int px = (int) Math.round(125 + x * Math.cos(turn) - y * Math.sin(turn));
                int py = (int) Math.round(60 + x * Math.sin(turn) + y * Math.cos(turn));
                int c = i % 11 == 2 ? PALE : ring == 2 && running ? GOLD : col;
                g.fill(px, py, px + (i % 11 == 2 ? 2 : 1), py + 1, c);
            }
        }
        if (arming)
            for (int j = 0; j < 8; j++) {
                double a = j * Math.PI / 4;
                for (int k = 0; k < 9; k++) {
                    double r = 30 - (t * 26 % 22) - k * .7;
                    int x = 125 + (int) (r * Math.cos(a)), y = 60 + (int) (r * Math.sin(a));
                    g.fill(x, y, x + 1, y + 1, k < 6 ? 0xff3986cd : PALE);
                }
            }
        if (running || arming) {
            int radius =
                    running
                            ? 9 + (int) (Math.cos(5 * t) * 2)
                            : 3 + (IGNITION - menu.get(LASER)) / 18;
            for (int y = -radius; y <= radius; y++) {
                int half = (int) Math.sqrt(radius * radius - y * y);
                g.fill(
                        125 - half,
                        60 + y,
                        126 + half,
                        61 + y,
                        Math.abs(y) > radius * .65 ? 0xffec8544 : GOLD);
            }
            g.fill(122, 57, 129, 64, 0xfffffae7);
        }
        if (arming)
            g.fittedText(Component.literal((IGNITION - menu.get(LASER)) + "%"), 125, 91, 66, PALE);
        else if (reactor())
            g.fittedText(
                    text(
                            state == 0 && menu.get(EXPORT) != 0
                                    ? "return"
                                    : state == 0
                                            ? "need" + menu.get(REASON)
                                            : state == 3 ? "hold" : "active"),
                    125,
                    91,
                    83,
                    state == 3 ? GOLD : PALE);
    }

    private static void bar(
            PanelCanvas g, int x, int y, int width, int height, int n, int max, int col) {
        g.fill(x, y, x + width, y + height, 0xff030c16);
        if (n > 0 && max > 0)
            g.fill(
                    x,
                    y,
                    x + Math.min(width, Math.max(1, (int) ((long) n * width / max))),
                    y + height,
                    col);
    }

    private void button(
            PanelCanvas g, int x, int action, String key, int color, int hover, boolean enabled) {
        boolean over = action == hover && enabled;
        g.fill(x, 128, x + 74, 150, enabled ? color : 0xff31506a);
        g.fill(x + 1, 129, x + 73, 149, over ? 0xff31556c : 0xff10253c);
        g.fittedText(text(key), x + 37, 135, 68, enabled ? color : MUTED);
    }

    private void tank(PanelCanvas g, int i, int x, int y, String label, int color, int hover) {
        int code = menu.get(ID + i), n = menu.get(VOLUME + i);
        Component name =
                code == 0
                        ? text(label)
                        : Component.translatable(
                                code == WATER
                                        ? "block.minecraft.water"
                                        : "fluid.mhera." + id(code).substring(6));
        if (hover == SWAP + i) g.fill(x + 1, y + 1, x + 67, y + 35, 0x443acbe8);
        g.fittedText(name, x + 34, y + 5, 61, color);
        g.fittedText(Component.literal(num(n) + " mB"), x + 34, y + 17, 61, PALE);
        bar(g, x + 5, y + 29, 58, 3, n, menu.get(LIMIT + i), color);
    }

    @Override
    protected int actionAt(int x, int y, int button) {
        if (button != 0) return -1;
        if (turbine()) {
            if (y < TANK_Y || y >= TANK_Y + TANK_H) return -1;
            if (x >= IN_X && x < IN_X + TANK_W) return SWAP;
            if (x >= OUT_X && x < OUT_X + TANK_W) return SWAP + 2;
            return -1;
        }
        if (y >= 24 && y < 60) {
            if (x >= 9 && x < 77) return SWAP;
            if (x >= 173 && x < 241) return SWAP + 2;
        }
        if (!reactor()) return -1;
        if (x >= 211 && x < 241 && y >= 169 && y < 237 && (y - 169) % 14 < 12)
            return THROTTLE + (y - 169) / 14;
        if (x >= 9 && x < 77 && y >= 64 && y < 100) return SWAP + 1;
        if (y >= 128 && y < 150 && x >= 9 && x < 241 && (x - 9) % 79 < 74) return (x - 9) / 79;
        return -1;
    }

    @Override
    protected Component tooltipAt(int x, int y) {
        int action = actionAt(x, y, 0);
        if (action < 0) return null;
        if (action >= THROTTLE)
            return Component.translatable(
                    "gui.ecera.fusion.throttle", (100 - (action - THROTTLE) * 20) + "%");
        if (action >= SWAP)
            return Component.translatable(
                    "gui.ecera.fusion.tank", num(menu.get(LIMIT + action - SWAP)));
        return text(action == START_BUTTON ? "laser" : action == MODE ? "change" : "export");
    }
}
