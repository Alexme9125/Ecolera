package com.ecolera.ecera.dynamo;

import static com.ecolera.ecera.dynamo.DynamoMenu.*;

import com.machinera.mhera.gui.AuthoredScreen;
import com.machinera.mhera.gui.PanelCanvas;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/** Shaft load, generation, grid delivery and the six physical couplings. */
public final class DynamoScreen extends AuthoredScreen<DynamoMenu> {
    private static final String PANEL = "ecera:shaft_dynamo";
    private static final int INK = 0xff293847,
            CYAN = 0xff8de6ee,
            GOLD = 0xffffcb74,
            MINT = 0xff86f4bd;
    private static final Direction[] ORDER = {
        Direction.NORTH,
        Direction.EAST,
        Direction.UP,
        Direction.SOUTH,
        Direction.WEST,
        Direction.DOWN
    };

    /** Creates the readout and the player inventory panel. */
    public DynamoScreen(DynamoMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
    }

    private static String number(int n) {
        return String.format(Locale.ROOT, "%,d", n);
    }

    private static Component label(String key, Object... values) {
        return Component.translatable("gui.ecera.dynamo." + key, values);
    }

    @Override
    protected void paint(PanelCanvas g) {
        g.background(PANEL, WIDTH, HEIGHT);
        int rate = menu.get(RATE), stored = menu.get(STORED), cap = menu.get(CAPACITY);
        int input = menu.get(INPUT), mask = menu.get(MASK);
        g.fittedText(title, 64, 7, 108, INK);
        g.fittedText(label("rated", number(rate)), 173, 7, 90, INK);
        int frame = input > 0 ? 1 + Math.floorMod(System.nanoTime() / 90_000_000L, 6) : 0;
        int variant =
                switch (Integer.bitCount(mask)) {
                    case 4 -> 1;
                    case 6 -> 2;
                    default -> 0;
                };
        g.blit("ecera:shaft_rotors", 12, 26, 60 * variant, 0, 60, 48);
        g.blit("ecera:shaft_rotors", 34, 35, 28 * frame, 48 + 28 * variant, 28, 28);
        // One illuminated contact for each usable shaft, in the order of the face readouts.
        for (int i = 0; i < ORDER.length; i++) {
            Direction face = ORDER[i];
            int x = 11 + 70 * (i % 3), y = 78 + 17 * (i / 3);
            boolean enabled = (mask & (1 << face.ordinal())) != 0;
            int ku = menu.get(SHAFT + face.ordinal());
            int color = !enabled ? 0xff768796 : ku > 0 ? CYAN : 0xffdce8ef;
            int contact = 28 + 7 * i;
            g.fill(
                    contact,
                    69,
                    contact + 5,
                    71,
                    !enabled ? 0xff354858 : ku > 0 ? CYAN : 0xff8eacbd);
            g.fittedText(label(face.getSerializedName()), x + 14, y + 3, 24, color);
            g.fittedText(Component.literal(enabled ? number(ku) : "–"), x + 48, y + 3, 34, color);
        }
        // ShaftBank limits the draw to free space. One accepted KU adds one FE.
        meter(g, 25, input, rate, "input", CYAN);
        meter(g, 42, input, rate, "generation", GOLD);
        meter(g, 59, menu.get(OUTPUT), rate, "output", MINT);
        g.fittedText(
                Component.literal(number(stored) + " / " + number(cap) + " FE"),
                114,
                115,
                190,
                CYAN);
        if (stored > 0 && cap > 0)
            g.blit(PANEL, 18, 129, 0, 236, Math.max(1, (int) (192L * stored / cap)), 6);
    }

    private static void meter(PanelCanvas g, int y, int value, int rate, String key, int color) {
        g.fittedText(label(key), 114, y + 2, 55, color);
        g.fittedText(
                Component.literal(number(value) + (key.equals("input") ? " KU/t" : " FE/t")),
                180,
                y + 2,
                71,
                color);
        if (value > 0 && rate > 0)
            g.fill(
                    87,
                    y + 12,
                    87 + Math.min(128, Math.max(1, (int) (128L * value / rate))),
                    y + 14,
                    color);
    }

    @Override
    protected Component tooltipAt(int x, int y) {
        if (x < 11 || x >= 219 || y < 78 || y >= 110 || (x - 11) % 70 >= 68 || (y - 78) % 17 >= 15)
            return null;
        var side = ORDER[(y - 78) / 17 * 3 + (x - 11) / 70];
        if ((menu.get(MASK) & (1 << side.ordinal())) == 0) return null;
        return label(side.getSerializedName())
                .copy()
                .append("  " + number(menu.get(SHAFT + side.ordinal())) + " KU/t");
    }
}
