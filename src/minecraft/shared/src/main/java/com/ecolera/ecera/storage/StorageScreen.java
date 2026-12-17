package com.ecolera.ecera.storage;

import static com.ecolera.ecera.storage.StorageMenu.*;
import static com.ecolera.ecera.storage.StorageScreenText.key;

import com.ecolera.ecera.common.storage.StorageKind;
import com.machinera.mhera.gui.AuthoredScreen;
import com.machinera.mhera.gui.PanelCanvas;
import com.machinera.mhera.industrial.WorkshopPlatform;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Machinera panel with indexed item samples or a graduated fluid column. */
public final class StorageScreen extends AuthoredScreen<StorageMenu> {
    private static final int INK = 0xff263340, LIGHT = 0xffd3f9ef;
    private static final int[] X = {10, 57, 105, 162, 221};
    private static final int[] WIDTH = {45, 46, 48, 19, 19};

    public StorageScreen(StorageMenu menu, Inventory player, Component title) {
        super(menu, player, title, 250, 230);
    }

    @Override
    protected void paint(PanelCanvas g) {
        paint(g, -1, -1);
    }

    @Override
    protected void paint(PanelCanvas g, int x, int y) {
        if (menu.editing()) {
            StoragePortPanel.draw(g, menu, x, y);
            return;
        }
        g.background(
                menu.hub()
                        ? "ecera:energy_hub"
                        : menu.tank() ? "ecera:giant_tank" : "ecera:item_storage",
                250,
                230);
        if (menu.hub()) {
            g.fittedText(title, 61, 7, 103, INK);
            g.fittedText(
                    Component.translatable(
                            "gui.ecera.storage.hub.rate", grouped(menu.get(HUB_RATE))),
                    178,
                    7,
                    123,
                    INK);
        } else g.fittedText(title, 125, 7, 216, INK);
        int used = menu.get(USED), capacity = menu.get(LIMIT);
        String total = grouped(used) + " / " + grouped(capacity) + (menu.tank() ? " mB" : "");
        if (menu.tank()) {
            int id = menu.get(FLUID);
            int h = used > 0 && capacity > 0 ? Math.max(1, (int) (95L * used / capacity)) : 0;
            if (h > 0) g.fluid(id, 21, 125 - h, 44, h);
            for (int i = 1; i < 10; i++) {
                int tick = 125 - 95 * i / 10;
                g.fill(21, tick, i == 5 ? 32 : 27, tick + 1, 0xbbe4fafa);
            }
            g.fittedText(
                    used == 0 ? key("empty") : WorkshopPlatform.previewFluid(id),
                    155,
                    35,
                    141,
                    LIGHT);
            g.fittedText(Component.literal(total), 155, 51, 142, LIGHT);
            g.fittedText(key("exchange"), 155, 112, 141, INK);
            if (inside(x, y, 143, 76, 24, 24)) g.fill(143, 76, 167, 100, 0x55ffffff);
            return;
        }
        StoragePortPanel.drawEntry(g, x, y);
        if (menu.hub()) {
            long stored = menu.getLong(HUB_FE), max = menu.getLong(HUB_CAPACITY);
            g.fittedText(
                    Component.literal(grouped(stored) + " / " + grouped(max) + " FE"),
                    125,
                    23,
                    223,
                    LIGHT);
            if (max > 0) g.fill(12, 34, 12 + (int) (226L * stored / max), 36, 0xff51d5bd);
            g.fittedText(
                    Component.translatable("gui.ecera.storage.hub.cells", total), 56, 44, 91, INK);
            g.fittedText(Component.literal("I/O"), 227, 199, 24, INK);
        } else {
            g.fittedText(Component.literal(total), 82, 23, 138, LIGHT);
            boolean active = menu.get(ACTIVE) > 0;
            g.fittedText(
                    active ? Component.literal(StorageKind.FE_PER_TICK + " FE/t") : key("no_fe"),
                    202,
                    23,
                    70,
                    active ? LIGHT : 0xffffbd7e);
            if (capacity > 0) g.fill(12, 34, 12 + (int) (141L * used / capacity), 36, 0xff51d5bd);
        }
        for (int i = menu.hub() ? TOGGLE : 0; i < X.length; i++) {
            boolean selected = i == (menu.boxes() ? BOXES : ITEMS);
            boolean hover = inside(x, y, X[i], 40, WIDTH[i], 16);
            if (selected || hover)
                g.fill(X[i] + 1, 41, X[i] + WIDTH[i] - 1, 55, selected ? 0xff31565d : 0x66ffffff);
            Component label =
                    switch (i) {
                        case ITEMS -> key("items");
                        case BOXES -> key("boxes");
                        case TOGGLE -> key(menu.grid() ? "list" : "grid");
                        default -> Component.literal(i == PREV ? "<" : ">");
                    };
            g.fittedText(label, X[i] + WIDTH[i] / 2, 44, WIDTH[i] - 4, selected ? LIGHT : INK);
        }
        g.fittedText(
                Component.literal((menu.get(PAGE) + 1) + "/" + menu.get(PAGES)), 201, 44, 37, INK);
        for (int i = 0; i < menu.pageSize(); i++) {
            int left = 13 + (menu.grid() ? (i % 5) * 46 : 0);
            int top = 61 + (menu.grid() ? i / 5 : i) * 20;
            int w = menu.grid() ? 45 : 227;
            if (inside(x, y, left - 2, top - 2, w, 20))
                g.fill(left - 2, top - 2, left + w - 2, top + 18, 0x4487ecdb);
            g.slot(left, top);
            int count = menu.get(QUANTITY + i);
            if (count == 0) continue;
            if (!menu.grid()) g.fittedText(menu.sample(i).getHoverName(), 103, top + 4, 137, LIGHT);
            g.fittedText(
                    Component.literal(Integer.toString(count)),
                    menu.grid() ? left + 30 : 206,
                    top + 4,
                    menu.grid() ? 24 : 58,
                    0xfff4e1a0);
        }
        if (menu.hub()) {
            if (inside(x, y, 10, 169, 26, 26)) g.fill(10, 169, 36, 195, 0x66ffffff);
        } else {
            int height = menu.get(FE) * 47 / StorageKind.BUFFER_FE;
            g.fill(19, 211 - height, 27, 211, 0xfff0bc4c);
        }
        if (inside(x, y, 214, 169, 26, 26)) g.fill(214, 169, 240, 195, 0x66ffffff);
        if (menu.get(QUANTITY) == 0)
            g.fittedText(
                    key(
                            menu.hub()
                                    ? "hub.add"
                                    : menu.boxes()
                                            ? "add_boxes"
                                            : capacity == 0 ? "need_boxes" : "add_items"),
                    128,
                    94,
                    177,
                    LIGHT);
    }

    static String grouped(long value) {
        String digits = Long.toString(value);
        if (digits.length() <= 3) return digits;
        var text = new StringBuilder(digits);
        for (int i = digits.length() - 3; i > 0; i -= 3) text.insert(i, ',');
        return text.toString();
    }

    private static boolean inside(int x, int y, int l, int t, int w, int h) {
        return x >= l && x < l + w && y >= t && y < t + h;
    }

    @Override
    protected int actionAt(int x, int y, int button) {
        if (button != 0 && button != 1) return -1;
        if (menu.editing()) return StoragePortPanel.action(menu, x, y, button);
        if (menu.tank())
            return inside(x, y, 143, 76, 24, 24) || inside(x, y, 21, 30, 44, 95) ? EXCHANGE : -1;
        if (StoragePortPanel.entry(x, y)) return PORTS;
        if (menu.hub()) {
            if (inside(x, y, 10, 169, 26, 26)) return DEPOSIT;
            if (inside(x, y, 214, 169, 26, 26) && menu.getCarried().isEmpty())
                return button == 1 ? REMOVE_ONE_IO : REMOVE_IO;
        }
        for (int i = menu.hub() ? TOGGLE : 0; i < X.length; i++)
            if (inside(x, y, X[i], 40, WIDTH[i], 16)) return i;
        if (inside(x, y, 214, 169, 26, 26)) return DEPOSIT;
        if (!inside(x, y, 11, 59, 228, 80)) return -1;
        if (!menu.getCarried().isEmpty()) return DEPOSIT;
        int row = (y - 59) / 20;
        int cell = menu.grid() ? row * 5 + (x - 11) / 46 : row;
        return (button == 1 ? TAKE_ONE : TAKE) + cell;
    }

    @Override
    protected Component tooltipAt(int x, int y) {
        if (menu.tank()) return actionAt(x, y, 0) == EXCHANGE ? key("exchange") : null;
        if (menu.editing()) return StoragePortPanel.tooltip(menu, x, y);
        if (StoragePortPanel.entry(x, y)) return key(menu.hub() ? "hub.ports" : "ports.title");
        if (menu.hub() && inside(x, y, 214, 169, 26, 26)) return key("hub.upgrade");
        if (!menu.hub() && inside(x, y, 12, 149, 23, 67))
            return Component.literal(menu.get(FE) + " / " + StorageKind.BUFFER_FE + " FE");
        int action = actionAt(x, y, 0);
        if (action == DEPOSIT)
            return key(menu.hub() ? "hub.add" : menu.boxes() ? "add_boxes" : "add_items");
        if (action >= TAKE && action < TAKE_ONE && !menu.sample(action - TAKE).isEmpty()) {
            var name = menu.sample(action - TAKE).getHoverName();
            return Component.translatable(
                    menu.hub() ? "gui.ecera.storage.hub.take" : "gui.ecera.storage.take",
                    name,
                    menu.get(QUANTITY + action - TAKE));
        }
        return null;
    }
}
