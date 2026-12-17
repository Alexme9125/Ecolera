package com.ecolera.ecera.storage;

import static com.ecolera.ecera.storage.StorageMenu.*;
import static com.ecolera.ecera.storage.StorageScreenText.key;

import com.ecolera.ecera.common.giant.GiantCornerPort;
import com.ecolera.ecera.common.giant.GiantPortPermissions;
import com.ecolera.ecera.common.storage.ItemPortSettings;
import com.machinera.mhera.gui.PanelCanvas;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/** North-up plan of the bottom layer. All selection and filter state comes from the menu. */
final class StoragePortPanel {
    private static final int WHITE = 0xffedf6ff, MUTED = 0xffa8bed0, MINT = 0xff87f4df;
    private static final int[] LIGHT = {0xff56d8cc, 0xff5db9ff, 0xffffb957, 0xffdf746e};
    private static final String SHEET = "ecera:storage_ports";
    private static final GiantCornerPort[] PORT_LIST = GiantCornerPort.values();
    private static final String[] MODES = {"full", "input", "output", "blocked"};

    private StoragePortPanel() {}

    private static Component name(GiantCornerPort port) {
        return key("ports." + port.name().toLowerCase(Locale.ROOT));
    }

    private static Component modeName(int code) {
        return key("ports." + MODES[code]);
    }

    private static int left(GiantCornerPort port) {
        var face = ItemPortSettings.face(port);
        return 55
                - 8
                + (face.stepX() == 0 ? 16 * ItemPortSettings.offset(port).x() : 35 * face.stepX());
    }

    private static int top(GiantCornerPort port) {
        var face = ItemPortSettings.face(port);
        return 77
                - 8
                + (face.stepZ() == 0 ? 16 * ItemPortSettings.offset(port).z() : 35 * face.stepZ());
    }

    private static boolean hit(int x, int y, int l, int t, int w, int h) {
        return x >= l && x < l + w && y >= t && y < t + h;
    }

    static boolean entry(int x, int y) {
        return hit(x, y, 214, 146, 26, 20);
    }

    private static void gear(PanelCanvas g, int x, int y) {
        g.blit("ecera:icons/port_access_gear", x, y, 0, 0, 16, 16, 16, 16);
    }

    static void drawEntry(PanelCanvas g, int x, int y) {
        boolean hover = entry(x, y);
        g.fill(214, 146, 240, 166, 0xff263647);
        g.fill(215, 147, 239, 165, hover ? MINT : 0xff89a3b9);
        g.fill(215, 148, 239, 165, hover ? 0xff216374 : 0xff344b61);
        g.fill(215, 163, 239, 165, 0xff1a2c3d);
        gear(g, 219, 148);
    }

    static void draw(PanelCanvas g, StorageMenu menu, int x, int y) {
        int hovered = action(menu, x, y, 0);
        var modes = new GiantPortPermissions(menu.get(PERMISSIONS));
        var selected = menu.selected();
        var current = modes.get(selected);
        g.background(SHEET, 250, 230);
        gear(g, 13, 10);
        g.fittedText(key(menu.hub() ? "hub.ports" : "ports.title"), 62, 14, 62, WHITE);
        g.fittedText(name(selected), 141, 14, 84, MINT);
        if (hovered == BACK) g.fill(190, 10, 237, 25, 0x55affffe);
        g.fittedText(key("ports.done"), 213, 14, 43, WHITE);

        g.fittedText(key("ports.north"), 55, 57, 13, MINT);
        g.fittedText(key("ports.south"), 55, 89, 13, MUTED);
        g.fittedText(key("ports.west"), 39, 73, 13, MUTED);
        g.fittedText(key("ports.east"), 71, 73, 13, MUTED);
        for (var port : PORT_LIST) {
            int l = left(port), t = top(port);
            boolean active = selected == port;
            boolean hot = hovered == SELECT + port.ordinal();
            int code = modes.get(port).code();
            g.fill(l, t, l + 16, t + 16, active ? WHITE : hot ? MINT : 0xff4f697e);
            g.fill(l + 1, t + 1, l + 15, t + 15, active || hot ? 0xff395970 : 0xff223443);
            g.blit(SHEET, l + 5, t + 4, code * 8, 232, 7, 7);
            if (active) {
                var face = ItemPortSettings.face(port);
                int cx = l + 8 - face.stepX() * 10, cy = t + 8 - face.stepZ() * 10;
                g.fill(cx - 2, cy - 2, cx + 2, cy + 2, LIGHT[code]);
            }
        }

        for (int i = 0; i < 4; i++) {
            int l = 108 + 33 * i;
            boolean on = current.code() == i;
            boolean hot = hovered == SET_MODE + i;
            g.fill(l, 34, l + 31, 60, on ? LIGHT[i] : hot ? WHITE : 0xff496277);
            g.fill(l + 1, 35, l + 30, on ? 58 : 59, on || hot ? 0xff354f65 : 0xff203346);
            g.blit(SHEET, l + 12, 38, i * 8, 232, 7, 7);
            g.fittedText(modeName(i), l + 15, 48, 28, on ? WHITE : MUTED);
        }
        if (menu.hub()) {
            g.fill(105, 65, 241, 120, 0xff1a2c3d);
            for (int row = 0; row < 2; row++) {
                boolean enabled = row == 0 ? current.allowsInput() : current.allowsOutput();
                int top = 74 + row * 27;
                int color = enabled ? LIGHT[row + 1] : MUTED;
                g.blit(SHEET, 112, top + 1, (row + 1) * 8, 232, 7, 7);
                g.fittedText(key(row == 0 ? "ports.in" : "ports.out"), 139, top, 36, color);
                g.fittedText(
                        Component.literal(
                                StorageScreen.grouped(enabled ? menu.get(HUB_RATE) : 0) + " FE/t"),
                        198,
                        top,
                        78,
                        color);
            }
            g.fittedText(key("hub.hint"), 125, 129, 223, MINT);
            return;
        }
        for (int row = 0; row < 2; row++) {
            int t = 65 + row * 28;
            boolean enabled = row == 0 ? current.allowsInput() : current.allowsOutput();
            int color = enabled ? LIGHT[row + 1] : 0xff738392;
            g.fill(107, t + 3, 109, t + 24, color);
            g.fittedText(
                    key(row == 0 ? "ports.in" : "ports.out"),
                    130,
                    t + 10,
                    39,
                    enabled ? WHITE : MUTED);
            if (!enabled) g.fill(152, t + 4, 235, t + 24, 0x660f1924);
        }
        g.fittedText(
                key(menu.getCarried().isEmpty() ? "ports.hint" : "ports.copy"),
                125,
                129,
                223,
                MINT);
    }

    static int action(StorageMenu menu, int x, int y, int button) {
        if (button == 0) {
            if (hit(x, y, 189, 9, 49, 17)) return BACK;
            for (var port : PORT_LIST) {
                if (hit(x, y, left(port), top(port), 16, 16)) return SELECT + port.ordinal();
            }
            for (int i = 0; i < 4; i++) {
                if (hit(x, y, 108 + i * 33, 34, 31, 26)) return SET_MODE + i;
            }
        }
        if (menu.hub()) return -1;
        for (int cell = 0; cell < ItemPortSettings.PER_PORT; cell++) {
            if (hit(x, y, filterX(cell) - 1, filterY(cell) - 1, 18, 18))
                return (button == 1 ? CLEAR_FILTER : SET_FILTER) + cell;
        }
        return -1;
    }

    static Component tooltip(StorageMenu menu, int x, int y) {
        int action = action(menu, x, y, 0);
        if (action >= SELECT && action < SET_MODE) {
            var port = ItemPortSettings.port(action - SELECT);
            var mode = new GiantPortPermissions(menu.get(PERMISSIONS)).get(port);
            return Component.translatable(
                    "gui.ecera.storage.ports.summary", name(port), modeName(mode.code()));
        }
        if (action >= SET_MODE && action < SET_FILTER)
            return menu.hub()
                    ? modeName(action - SET_MODE)
                    : Component.translatable("gui.ecera.port.mode." + MODES[action - SET_MODE]);
        if (action >= SET_FILTER) return key("ports.copy");
        return null;
    }
}
