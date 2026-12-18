package com.ecolera.ecera.giant;

import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.giant.GiantCornerPort;
import com.ecolera.ecera.common.giant.PortAccessMode;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Flagship 256x236 sci-fi industrial GUI for 3x3x3 Giant Machines, pixel-aligned verbatim to
 * {@code assets-gen/gui_coordinates.json}, including the interactive 8 lower-corner port
 * permission top-down matrix popup.
 */
public final class GiantMachineScreen extends EceraScreenBase<GiantMachineMenu> {

    private static final String TEX_GUI = "textures/gui/giant_machine.png";
    private static final String TEX_FLUID_RECYCLER = "textures/gui/giant_fluid_recycler.png";
    private static final String TEX_GEAR = "textures/gui/icons/port_access_gear.png";
    private static final String TEX_SPREAD = "textures/gui/icons/auto_spread.png";

    private static final int GUI_W = 256;
    private static final int GUI_H = 236;

    private static final int[][] MICRO_BAR_POS = {
        {13, 43}, {33, 43}, {53, 43},
        {13, 67}, {33, 67}, {53, 67},
        {13, 91}, {33, 91}, {53, 91}
    };

    private static final int[][] INPUT_ITEM_POS = {
        {13, 25}, {33, 25}, {53, 25},
        {13, 49}, {33, 49}, {53, 49},
        {13, 73}, {33, 73}, {53, 73}
    };

    // Gear button rect [224, 114, 20, 20]
    private static final int GEAR_X = 224;
    private static final int GEAR_Y = 114;
    private static final int GEAR_W = 20;
    private static final int GEAR_H = 20;

    // Auto-spread toggle button rect [102, 81, 20, 20]
    private static final int SPREAD_X = 102;
    private static final int SPREAD_Y = 81;
    private static final int SPREAD_W = 20;
    private static final int SPREAD_H = 20;

    // Modal 8-corner port permission top-down matrix popup rect (GUI-local)
    private static final int MODAL_X = 32;
    private static final int MODAL_Y = 22;
    private static final int MODAL_W = 192;
    private static final int MODAL_H = 166;
    private static final int CLOSE_X = MODAL_X + MODAL_W - 16;
    private static final int CLOSE_Y = MODAL_Y + 4;

    private record PortTile(GiantCornerPort port, String shortCode, String langKey, int x, int y) {}

    // Top-down layout viewed from in front of the machine (BACK at top, FRONT at bottom, LEFT on
    // left, RIGHT on right)
    private static final List<PortTile> PORT_TILES =
            List.of(
                    new PortTile(
                            GiantCornerPort.BACK_LEFT,
                            "BL",
                            "gui.ecera.port.back_left",
                            MODAL_X + 54,
                            MODAL_Y + 34),
                    new PortTile(
                            GiantCornerPort.BACK_RIGHT,
                            "BR",
                            "gui.ecera.port.back_right",
                            MODAL_X + 108,
                            MODAL_Y + 34),
                    new PortTile(
                            GiantCornerPort.LEFT_BACK,
                            "LB",
                            "gui.ecera.port.left_back",
                            MODAL_X + 18,
                            MODAL_Y + 62),
                    new PortTile(
                            GiantCornerPort.LEFT_FRONT,
                            "LF",
                            "gui.ecera.port.left_front",
                            MODAL_X + 18,
                            MODAL_Y + 90),
                    new PortTile(
                            GiantCornerPort.RIGHT_BACK,
                            "RB",
                            "gui.ecera.port.right_back",
                            MODAL_X + 144,
                            MODAL_Y + 62),
                    new PortTile(
                            GiantCornerPort.RIGHT_FRONT,
                            "RF",
                            "gui.ecera.port.right_front",
                            MODAL_X + 144,
                            MODAL_Y + 90),
                    new PortTile(
                            GiantCornerPort.FRONT_LEFT,
                            "FL",
                            "gui.ecera.port.front_left",
                            MODAL_X + 54,
                            MODAL_Y + 118),
                    new PortTile(
                            GiantCornerPort.FRONT_RIGHT,
                            "FR",
                            "gui.ecera.port.front_right",
                            MODAL_X + 108,
                            MODAL_Y + 118));

    private static final int TILE_W = 30;
    private static final int TILE_H = 22;

    private boolean portModalOpen;

    public GiantMachineScreen(GiantMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, GUI_W, GUI_H);
    }

    @Override
    protected boolean isModalOpen() {
        return portModalOpen;
    }

    @Override
    protected boolean closeModalOnEscape() {
        if (portModalOpen) {
            portModalOpen = false;
            return true;
        }
        return false;
    }

    @Override
    protected void drawBackground(EceraCanvas c, int relMouseX, int relMouseY) {
        boolean fluidRecycler = menu.isFluidRecycler();
        String bgTex = fluidRecycler ? TEX_FLUID_RECYCLER : TEX_GUI;

        // 1. Main 256x236 panel
        c.blit(bgTex, 0, 0, 0, 0, GUI_W, GUI_H);

        // 2. Header status LED inside [152, 4, 96, 11]
        boolean active = menu.isMachineActive();
        c.blit(bgTex, 155, 6, active ? 128 : 138, 238, 8, 8);

        // 3. Central FE core vertical bar [80, 25, 14, 52] using tiled eu_segment_fill [52, 238, 14, 16]
        long feCap = menu.energyCapacity();
        long feStored = menu.storedFe();
        int feFillPx = feCap > 0 ? Math.min(52, (int) ((double) feStored / feCap * 52.0)) : 0;
        if (feFillPx > 0) {
            int remaining = feFillPx;
            int drawBottom = 25 + 52;
            while (remaining > 0) {
                int segH = Math.min(16, remaining);
                c.blit(bgTex, 80, drawBottom - segH, 52, 238 + (16 - segH), 14, segH);
                drawBottom -= segH;
                remaining -= segH;
            }
        }

        if (fluidRecycler) {
            // Wide fluid intake tank [14, 25, 32, 72]
            int tankCap = Math.max(1, menu.waterCapacityMb());
            int fluidPx = Math.min(72, (int) (((long) menu.waterMb() * 72L) / tankCap));
            if (fluidPx > 0) {
                int fluidId = menu.inputFluidRegistryId();
                if (fluidId > 0) {
                    int fluidY = 25 + (72 - fluidPx);
                    c.drawFluid(fluidId, 14, fluidY, 16, fluidPx);
                    c.drawFluid(fluidId, 30, fluidY, 16, fluidPx);
                }
            }
            for (int yOff = 0; yOff < 72; yOff += 16) {
                int h = Math.min(16, 72 - yOff);
                c.blit(bgTex, 14, 25 + yOff, 150, 238, 4, h);
                c.blit(bgTex, 38, 25 + yOff, 158, 238, 8, h);
            }

            // Flow arrow [112, 44, 24, 15] filled by 100 B Scrap progress
            long threshold = EceraConfigDefaults.GIANT_FLUID_RECYCLER_SCRAP_MB;
            long accum = menu.destroyedFluidMb();
            int arrowW =
                    active ? Math.max(2, Math.min(24, (int) ((accum * 24L) / threshold))) : 0;
            if (arrowW > 0) {
                c.blit(bgTex, 112, 44, 24, 238, arrowW, 15);
            }

            // 100 B Scrap accumulator bar [103, 88, 40, 6], sprite [212, 238, 40, 6]
            int scrapPx = Math.min(40, (int) ((accum * 40L) / threshold));
            if (scrapPx > 0) {
                c.blit(bgTex, 103, 88, 212, 238, scrapPx, 6);
            }
        } else {
            // 9 micro-progress bars below the 3x3 blue input slots
            int maxProgress = 0;
            for (int lane = 0; lane < 9; lane++) {
                int bx = MICRO_BAR_POS[lane][0];
                int by = MICRO_BAR_POS[lane][1];
                c.blit(bgTex, bx, by, 2, 243, 16, 3);
                int permille = menu.laneProgressPermille(lane);
                if (permille > maxProgress) {
                    maxProgress = permille;
                }
                int fillW = (permille * 16) / 1000;
                if (fillW > 0) {
                    c.blit(bgTex, bx, by, 2, 238, fillW, 3);
                }
            }

            // Main flow arrow [100, 44, 24, 15], sprite [24, 238, 24, 15]
            int arrowW = active ? Math.max(2, (maxProgress * 24) / 1000) : 0;
            if (arrowW > 0) {
                c.blit(bgTex, 100, 44, 24, 238, arrowW, 15);
            }

            // Input fluid column [130, 25, 16, 72] (Ore Washer water or custom addon input fluid)
            if (menu.usesWater()) {
                int waterCap = Math.max(1, menu.waterCapacityMb());
                int waterPx = Math.min(72, (int) (((long) menu.waterMb() * 72L) / waterCap));
                if (waterPx > 0) {
                    int fluidId = menu.inputFluidRegistryId();
                    if (fluidId <= 0) {
                        fluidId = GiantGasPlatform.fluidRegistryId(EceraIds.MINECRAFT_WATER_ID);
                    }
                    c.drawFluid(fluidId, 130, 25 + (72 - waterPx), 16, waterPx);
                }
                for (int yOff = 0; yOff < 72; yOff += 16) {
                    int h = Math.min(16, 72 - yOff);
                    c.blit(bgTex, 130, 25 + yOff, 150, 238, 16, h);
                }
            } else {
                // Subtle dimmed cover over washer-only water tank & container slots
                c.fill(128, 23, 148, 99, 0xCC2C3440);
                c.fill(129, 105, 147, 123, 0xCC2C3440);
                c.fill(129, 125, 147, 143, 0xCC2C3440);
            }

            // Auto-spread toggle button [102, 81, 20, 20]
            boolean spreadOn = menu.isAutoSpreadEnabled();
            boolean spreadHover =
                    !portModalOpen
                            && inside(relMouseX, relMouseY, SPREAD_X, SPREAD_Y, SPREAD_W, SPREAD_H);
            c.blit(
                    bgTex,
                    SPREAD_X + 1,
                    SPREAD_Y + 1,
                    (spreadOn || spreadHover) ? 190 : 170,
                    237,
                    18,
                    18);
            c.blitFull(TEX_SPREAD, SPREAD_X + 2, SPREAD_Y + 2, 16, 16);
            c.fill(
                    SPREAD_X + 15,
                    SPREAD_Y + 3,
                    SPREAD_X + 18,
                    SPREAD_Y + 6,
                    spreadOn ? 0xFF55FFFF : 0xFF3A4654);
        }

        // 7. Compact 8-corner port summary preview inside port_summary_lcd [153, 105, 64, 40]
        drawPortSummaryPreview(c);

        // 8. Gear button [224, 114, 20, 20]
        boolean gearHover =
                !portModalOpen && inside(relMouseX, relMouseY, GEAR_X, GEAR_Y, GEAR_W, GEAR_H);
        c.blit(bgTex, GEAR_X + 1, GEAR_Y + 1, gearHover ? 190 : 170, 237, 18, 18);
        c.blitFull(TEX_GEAR, GEAR_X + 2, GEAR_Y + 2, 16, 16);
    }

    private void drawPortSummaryPreview(EceraCanvas c) {
        // Mini 3x3 core box inside [153, 105, 64, 40]
        int cx = 177;
        int cy = 117;
        c.fill(cx, cy, cx + 16, cy + 16, 0xFF283747);
        c.fill(cx + 1, cy + 1, cx + 15, cy + 15, 0xFF1A2530);

        drawMiniPortDot(c, cx + 1, cy - 4, menu.portMode(GiantCornerPort.BACK_LEFT));
        drawMiniPortDot(c, cx + 11, cy - 4, menu.portMode(GiantCornerPort.BACK_RIGHT));
        drawMiniPortDot(c, cx + 1, cy + 17, menu.portMode(GiantCornerPort.FRONT_LEFT));
        drawMiniPortDot(c, cx + 11, cy + 17, menu.portMode(GiantCornerPort.FRONT_RIGHT));
        drawMiniPortDot(c, cx - 5, cy + 1, menu.portMode(GiantCornerPort.LEFT_BACK));
        drawMiniPortDot(c, cx - 5, cy + 11, menu.portMode(GiantCornerPort.LEFT_FRONT));
        drawMiniPortDot(c, cx + 17, cy + 1, menu.portMode(GiantCornerPort.RIGHT_BACK));
        drawMiniPortDot(c, cx + 17, cy + 11, menu.portMode(GiantCornerPort.RIGHT_FRONT));
    }

    private static void drawMiniPortDot(EceraCanvas c, int x, int y, PortAccessMode mode) {
        c.fill(x, y, x + 4, y + 3, modeColor(mode));
    }

    @Override
    protected void drawLabels(EceraCanvas c, int relMouseX, int relMouseY) {
        // Title (top-left)
        c.drawText(title, 8, 6, 0xFFDCE7F2, false);

        // Header LCD text [152, 4, 96, 11]
        String tierStr = menu.inputLimit() + " FE/t";
        c.drawScaledText(tierStr, 166, 7, 0.72F, 0xFF7BE8FF);

        if (menu.isFluidRecycler()) {
            // Live destruction rate LCD [99, 23, 49, 16]
            c.drawScaledText(
                    formatFluidRate(menu.lastTickFluidDestroyedMb()),
                    102,
                    28,
                    0.68F,
                    0xFF7DF9FF);

            // Live FE draw LCD [99, 64, 49, 15]
            c.drawScaledText(
                    formatCompact(menu.feDrawPerTick()) + " FE/t",
                    102,
                    69,
                    0.68F,
                    0xFFFFD166);

            // Expanded Telemetry LCD [10, 105, 138, 40]
            c.drawScaledText(
                    "FE: "
                            + formatCompact(menu.storedFe())
                            + " / "
                            + formatCompact(menu.energyCapacity()),
                    13,
                    109,
                    0.70F,
                    0xFF9BE8FF);
            String fid = menu.inputFluidId();
            String fluidLabel =
                    (menu.waterMb() <= 0 || fid.isEmpty())
                            ? Component.translatable("gui.ecera.gas.empty").getString()
                            : GiantGasPlatform.fluidDisplayName(fid).getString();
            c.drawScaledText(
                    fluidLabel
                            + ": "
                            + formatCompactMb(menu.waterMb())
                            + " / "
                            + formatCompactMb(menu.waterCapacityMb()),
                    13,
                    120,
                    0.68F,
                    0xFF62C8FF);
            c.drawScaledText(
                    Component.translatable(
                                    "gui.ecera.giant.scrap_progress",
                                    formatNumber(menu.destroyedFluidMb()),
                                    formatNumber(
                                            EceraConfigDefaults.GIANT_FLUID_RECYCLER_SCRAP_MB))
                            .getString(),
                    13,
                    131,
                    0.68F,
                    0xFF72F2C2);
            return;
        }

        // Per-lane batch badges (x1 / x2 / x3) drawn over active input slots
        for (int lane = 0; lane < 9; lane++) {
            int batch = menu.laneBatch(lane);
            if (batch > 0) {
                int ix = INPUT_ITEM_POS[lane][0];
                int iy = INPUT_ITEM_POS[lane][1];
                String badge = "x" + batch;
                c.fill(ix, iy, ix + 10, iy + 6, 0xCC0D2330);
                c.drawScaledText(badge, ix + 1, iy + 1, 0.65F, 0xFF66F2FF);
            }
        }

        // Active batch LCD [99, 23, 26, 16]
        c.drawScaledText(menu.activeTotalBatch() + "/" + menu.maxTotalBatch(), 102, 28, 0.72F, 0xFF7DF9FF);

        // Live FE draw LCD [99, 64, 26, 15]
        String drawTxt = formatCompact(menu.feDrawPerTick());
        c.drawScaledText(drawTxt, 102, 69, 0.72F, 0xFFFFD166);

        // Telemetry LCD [10, 105, 114, 40]
        c.drawScaledText(
                "FE: " + formatCompact(menu.storedFe()) + " / " + formatCompact(menu.energyCapacity()),
                13,
                109,
                0.72F,
                0xFF9BE8FF);
        c.drawScaledText(
                "OPS: "
                        + menu.activeTotalBatch()
                        + "/" + menu.maxTotalBatch() + "  DRAW: "
                        + formatNumber(menu.feDrawPerTick())
                        + " FE/t",
                13,
                120,
                0.68F,
                0xFFC9DCEB);
        if (menu.usesWater()) {
            String fid = menu.inputFluidId();
            String label =
                    (fid.isEmpty() || EceraIds.MINECRAFT_WATER_ID.equals(fid))
                            ? "H2O"
                            : GiantGasPlatform.fluidDisplayName(fid).getString();
            c.drawScaledText(
                    label + ": " + menu.waterMb() + " / " + menu.waterCapacityMb() + " mB",
                    13,
                    131,
                    0.70F,
                    0xFF62C8FF);
        } else {
            c.drawScaledText(
                    menu.inputLimit() + " FE/t",
                    13,
                    131,
                    0.70F,
                    0xFF8AA8C0);
        }
    }

    @Override
    protected void drawModalOverlay(EceraCanvas c, int relMouseX, int relMouseY) {
        if (!portModalOpen) {
            return;
        }
        // Dim backdrop over entire GUI panel
        c.fill(0, 0, GUI_W, GUI_H, 0xB0091018);

        // Modal beveled industrial frame
        c.fill(MODAL_X - 2, MODAL_Y - 2, MODAL_X + MODAL_W + 2, MODAL_Y + MODAL_H + 2, 0xFF4F5D6E);
        c.fill(MODAL_X, MODAL_Y, MODAL_X + MODAL_W, MODAL_Y + MODAL_H, 0xFF17222D);
        // Header strip
        c.fill(MODAL_X, MODAL_Y, MODAL_X + MODAL_W, MODAL_Y + 18, 0xFF233446);
        c.fill(MODAL_X, MODAL_Y + 18, MODAL_X + MODAL_W, MODAL_Y + 19, 0xFF39C5E8);
        c.drawText(
                Component.translatable("gui.ecera.giant.port_access_title"),
                MODAL_X + 6,
                MODAL_Y + 5,
                0xFFEAF6FF,
                false);

        // Close [X] button
        boolean closeHover = inside(relMouseX, relMouseY, CLOSE_X, CLOSE_Y, 12, 12);
        c.fill(
                CLOSE_X,
                CLOSE_Y,
                CLOSE_X + 12,
                CLOSE_Y + 12,
                closeHover ? 0xFFB83A3A : 0xFF3B4958);
        c.drawCenteredText("X", CLOSE_X + 6, CLOSE_Y + 2, 0xFFFFFFFF);

        // Central 3x3 top-down diagram body
        int boxX = MODAL_X + 54;
        int boxY = MODAL_Y + 62;
        int boxW = 84;
        int boxH = 50;
        c.fill(boxX - 1, boxY - 1, boxX + boxW + 1, boxY + boxH + 1, 0xFF56697D);
        c.fill(boxX, boxY, boxX + boxW, boxY + boxH, 0xFF263340);
        c.drawCenteredText("3x3x3", boxX + boxW / 2, boxY + 14, 0xFF9AC5DC);
        c.drawScaledText("BACK", boxX + 31, boxY + 3, 0.72F, 0xFF8AA3B8);
        c.drawScaledText("FRONT", boxX + 28, boxY + 41, 0.72F, 0xFF7BE8FF);

        // 8 clickable lower-corner port tiles
        for (PortTile tile : PORT_TILES) {
            PortAccessMode mode = menu.portMode(tile.port());
            boolean hovered = inside(relMouseX, relMouseY, tile.x(), tile.y(), TILE_W, TILE_H);
            int borderColor = hovered ? 0xFFFFFFFF : modeColor(mode);
            c.fill(tile.x(), tile.y(), tile.x() + TILE_W, tile.y() + TILE_H, borderColor);
            c.fill(
                    tile.x() + 1,
                    tile.y() + 1,
                    tile.x() + TILE_W - 1,
                    tile.y() + TILE_H - 1,
                    hovered ? 0xFF253749 : 0xFF1A2734);

            // Port icon sprite (12x12 from giant_machine.png y=238)
            int spriteU =
                    switch (mode) {
                        case FULL -> 70;
                        case INPUT -> 84;
                        case OUTPUT -> 98;
                        case BLOCKED -> 112;
                    };
            c.blit(TEX_GUI, tile.x() + 2, tile.y() + 5, spriteU, 238, 12, 12);
            c.drawScaledText(tile.shortCode(), tile.x() + 16, tile.y() + 8, 0.78F, 0xFFEAF6FF);
        }

        // Legend bar at bottom of modal
        int ly = MODAL_Y + MODAL_H - 18;
        c.fill(MODAL_X + 6, ly - 3, MODAL_X + MODAL_W - 6, ly - 2, 0xFF33475B);
        drawLegendSwatch(c, MODAL_X + 8, ly, PortAccessMode.FULL, "FULL");
        drawLegendSwatch(c, MODAL_X + 54, ly, PortAccessMode.INPUT, "IN");
        drawLegendSwatch(c, MODAL_X + 94, ly, PortAccessMode.OUTPUT, "OUT");
        drawLegendSwatch(c, MODAL_X + 138, ly, PortAccessMode.BLOCKED, "OFF");
    }

    private static void drawLegendSwatch(
            EceraCanvas c, int x, int y, PortAccessMode mode, String label) {
        c.fill(x, y + 2, x + 7, y + 9, modeColor(mode));
        c.drawScaledText(label, x + 10, y + 3, 0.72F, 0xFFD0E2F0);
    }

    @Override
    protected void drawTooltips(
            EceraCanvas c, int relMouseX, int relMouseY, int screenX, int screenY) {
        if (portModalOpen) {
            for (PortTile tile : PORT_TILES) {
                if (inside(relMouseX, relMouseY, tile.x(), tile.y(), TILE_W, TILE_H)) {
                    PortAccessMode mode = menu.portMode(tile.port());
                    c.renderTooltip(
                            List.of(
                                    Component.translatable(tile.langKey()),
                                    Component.translatable(modeLangKey(mode)),
                                    Component.translatable("gui.ecera.giant.port_access_hint")),
                            screenX,
                            screenY);
                    return;
                }
            }
            return;
        }

        // Gear button tooltip
        if (inside(relMouseX, relMouseY, GEAR_X, GEAR_Y, GEAR_W, GEAR_H)) {
            c.renderTooltip(
                    List.of(
                            Component.translatable("gui.ecera.giant.port_access_button"),
                            Component.translatable("gui.ecera.giant.port_access_hint")),
                    screenX,
                    screenY);
            return;
        }

        // Auto-spread toggle button tooltip [102, 81, 20, 20] (standard giant machines only)
        if (!menu.isFluidRecycler()
                && inside(relMouseX, relMouseY, SPREAD_X, SPREAD_Y, SPREAD_W, SPREAD_H)) {
            c.renderTooltip(
                    List.of(
                            Component.translatable("gui.ecera.giant.auto_spread"),
                            Component.translatable(
                                    menu.isAutoSpreadEnabled()
                                            ? "gui.ecera.giant.auto_spread.on"
                                            : "gui.ecera.giant.auto_spread.off"),
                            Component.translatable("gui.ecera.giant.auto_spread.hint")),
                    screenX,
                    screenY);
            return;
        }

        // FE core bar tooltip [80, 25, 14, 52]
        if (inside(relMouseX, relMouseY, 80, 25, 14, 52)) {
            c.renderTooltip(
                    List.of(
                            Component.translatable(
                                    "gui.ecera.giant.fe_stored",
                                    formatNumber(menu.storedFe()),
                                    formatNumber(menu.energyCapacity())),
                            Component.translatable(
                                    "gui.ecera.giant.tier",
                                    formatNumber(menu.inputLimit())),
                            Component.translatable(
                                    "gui.ecera.giant.fe_draw",
                                    formatNumber(menu.feDrawPerTick()))),
                    screenX,
                    screenY);
            return;
        }

        if (menu.isFluidRecycler()) {
            // Wide fluid tank tooltip [12, 23, 36, 76]
            if (inside(relMouseX, relMouseY, 12, 23, 36, 76)) {
                String fid = menu.inputFluidId();
                Component fluidName =
                        (menu.waterMb() <= 0 || fid.isEmpty())
                                ? Component.translatable("gui.ecera.gas.empty")
                                : GiantGasPlatform.fluidDisplayName(fid);
                c.renderTooltip(
                        List.of(
                                Component.empty()
                                        .append(fluidName)
                                        .append(
                                                ": "
                                                        + formatNumber(menu.waterMb())
                                                        + " / "
                                                        + formatNumber(menu.waterCapacityMb())
                                                        + " mB")),
                        screenX,
                        screenY);
                return;
            }
            // Live rate LCD tooltip [99, 23, 49, 16]
            if (inside(relMouseX, relMouseY, 99, 23, 49, 16)) {
                c.renderTooltip(
                        List.of(
                                Component.translatable(
                                        "gui.ecera.giant.fluid_rate",
                                        formatNumber(menu.lastTickFluidDestroyedMb()))),
                        screenX,
                        screenY);
                return;
            }
            // 100 B Scrap accumulator tooltip [99, 83, 49, 16]
            if (inside(relMouseX, relMouseY, 99, 83, 49, 16)) {
                c.renderTooltip(
                        List.of(
                                Component.translatable(
                                        "gui.ecera.giant.scrap_progress",
                                        formatNumber(menu.destroyedFluidMb()),
                                        formatNumber(
                                                EceraConfigDefaults
                                                        .GIANT_FLUID_RECYCLER_SCRAP_MB))),
                        screenX,
                        screenY);
                return;
            }
            return;
        }

        // Input fluid tank tooltip [128, 23, 20, 76]
        if (menu.usesWater() && inside(relMouseX, relMouseY, 128, 23, 20, 76)) {
            String fid = menu.inputFluidId();
            Component tooltipLine =
                    (fid.isEmpty() || EceraIds.MINECRAFT_WATER_ID.equals(fid))
                            ? Component.translatable(
                                    "gui.ecera.giant.water",
                                    formatNumber(menu.waterMb()),
                                    formatNumber(menu.waterCapacityMb()))
                            : Component.empty()
                                    .append(GiantGasPlatform.fluidDisplayName(fid))
                                    .append(
                                            ": "
                                                    + formatNumber(menu.waterMb())
                                                    + " / "
                                                    + formatNumber(menu.waterCapacityMb())
                                                    + " mB");
            c.renderTooltip(List.of(tooltipLine), screenX, screenY);
            return;
        }

        // Active batch LCD tooltip [99, 23, 26, 16]
        if (inside(relMouseX, relMouseY, 99, 23, 26, 16)) {
            c.renderTooltip(
                    List.of(
                            Component.translatable(
                                    "gui.ecera.giant.active_ops", menu.activeTotalBatch())),
                    screenX,
                    screenY);
        }
    }

    @Override
    protected boolean handleMouseClick(int relX, int relY, int button) {
        if (button != 0 && button != 1) {
            return portModalOpen;
        }
        if (portModalOpen) {
            // Close button or click outside modal
            if (inside(relX, relY, CLOSE_X, CLOSE_Y, 12, 12)
                    || !inside(relX, relY, MODAL_X, MODAL_Y, MODAL_W, MODAL_H)) {
                portModalOpen = false;
                return true;
            }
            // Click one of the 8 lower-corner port tiles
            for (PortTile tile : PORT_TILES) {
                if (inside(relX, relY, tile.x(), tile.y(), TILE_W, TILE_H)) {
                    int modeArg = -1;
                    if (button == 1) {
                        // Right-click cycles backwards
                        PortAccessMode cur = menu.portMode(tile.port());
                        modeArg = (cur.code() + 3) & 3;
                    }
                    GiantGasClientPlatform.sendToServer(
                            new GiantPortTogglePayload(
                                    menu.corePos(), tile.port().ordinal(), modeArg));
                    return true;
                }
            }
            return true;
        }

        if (inside(relX, relY, GEAR_X, GEAR_Y, GEAR_W, GEAR_H)) {
            portModalOpen = true;
            return true;
        }
        if (!menu.isFluidRecycler()
                && button == 0
                && inside(relX, relY, SPREAD_X, SPREAD_Y, SPREAD_W, SPREAD_H)) {
            GiantGasClientPlatform.sendToServer(new GiantAutoSpreadTogglePayload(menu.corePos()));
            return true;
        }
        return false;
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static int modeColor(PortAccessMode mode) {
        return switch (mode) {
            case FULL -> 0xFF34D8EB;
            case INPUT -> 0xFF3E8BFF;
            case OUTPUT -> 0xFFFF9838;
            case BLOCKED -> 0xFF6B7785;
        };
    }

    private static String modeLangKey(PortAccessMode mode) {
        return switch (mode) {
            case FULL -> "gui.ecera.port.mode.full";
            case INPUT -> "gui.ecera.port.mode.input";
            case OUTPUT -> "gui.ecera.port.mode.output";
            case BLOCKED -> "gui.ecera.port.mode.blocked";
        };
    }

    private static String formatNumber(long n) {
        return String.format(java.util.Locale.ROOT, "%,d", n);
    }

    private static String formatCompact(long n) {
        if (n >= 1_000_000) {
            return String.format(java.util.Locale.ROOT, "%.1fM", n / 1_000_000.0);
        }
        if (n >= 10_000) {
            return String.format(java.util.Locale.ROOT, "%.1fk", n / 1_000.0);
        }
        return String.valueOf(n);
    }

    private static String formatFluidRate(int mbPerTick) {
        if (mbPerTick <= 0) {
            return "0 B/t";
        }
        if (mbPerTick >= 100_000) {
            return String.format(java.util.Locale.ROOT, "%.0f B/t", mbPerTick / 1_000.0);
        }
        if (mbPerTick >= 1_000) {
            return String.format(java.util.Locale.ROOT, "%.1f B/t", mbPerTick / 1_000.0);
        }
        return mbPerTick + " mB/t";
    }

    private static String formatCompactMb(int mb) {
        if (mb >= 10_000) {
            if (mb % 1_000 == 0) {
                return formatNumber(mb / 1_000) + " B";
            }
            return String.format(java.util.Locale.ROOT, "%.1f B", mb / 1_000.0);
        }
        return formatNumber(mb) + " mB";
    }
}
