package com.ecolera.ecera.gas;

import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.WaterGasEngine;
import com.ecolera.ecera.giant.EceraCanvas;
import com.ecolera.ecera.giant.EceraScreenBase;
import com.ecolera.ecera.giant.GiantGasPlatform;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** GUI screen for {@code ecc2:water_gas_machine} ({@code water_gas_machine.png}, 176x180). */
public final class WaterGasMachineScreen extends EceraScreenBase<WaterGasMachineMenu> {

    private static final String TEX = "textures/gui/water_gas_machine.png";

    public WaterGasMachineScreen(
            WaterGasMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 180);
    }

    @Override
    protected void drawBackground(EceraCanvas c, int relMouseX, int relMouseY) {
        c.blit(TEX, 0, 0, 0, 0, 176, 180);

        // Water tank [14, 22, 16, 50]
        int waterH = (menu.waterMb() * 50) / WaterGasEngine.WATER_TANK_CAPACITY_MB;
        if (waterH > 0) {
            c.drawFluid(
                    GiantGasPlatform.fluidRegistryId(EceraIds.MINECRAFT_WATER_ID),
                    14,
                    22 + (50 - waterH),
                    16,
                    waterH);
        }
        c.blit(TEX, 14, 22, 180, 68, 16, 50);

        // Water gas tank [108, 22, 16, 50]
        int gasH = (menu.waterGasMb() * 50) / WaterGasEngine.GAS_TANK_CAPACITY_MB;
        if (gasH > 0) {
            c.drawFluid(
                    GiantGasPlatform.fluidRegistryId(EceraIds.WATER_GAS_ID),
                    108,
                    22 + (50 - gasH),
                    16,
                    gasH);
        }
        c.blit(TEX, 108, 22, 180, 68, 16, 50);

        // Solar status icon [84, 22, 14, 14]
        c.blit(TEX, 84, 22, 180, menu.isSolarActive() ? 34 : 50, 14, 14);

        // Progress arrow [60, 46, 24, 15]
        int arrowW = (menu.progressPermille() * 24) / 1000;
        if (arrowW > 0) {
            c.blit(TEX, 60, 46, 180, 0, arrowW, 15);
        }

        // Energy bolt [62, 65, 14, 14]
        int euH =
                Math.min(
                        14,
                        (int) (((long) menu.storedEu() * 14L) / Math.max(1, menu.energyCapacity())));
        if (euH > 0) {
            c.blit(TEX, 62, 65 + (14 - euH), 180, 18 + (14 - euH), 14, euH);
        }
    }

    @Override
    protected void drawLabels(EceraCanvas c, int relMouseX, int relMouseY) {
        c.drawCenteredText(title, 88, 6, 0xFF39424F);
    }

    @Override
    protected void drawTooltips(
            EceraCanvas c, int relMouseX, int relMouseY, int screenX, int screenY) {
        if (inside(relMouseX, relMouseY, 12, 20, 20, 54)) {
            c.renderTooltip(
                    List.of(
                            Component.translatable(
                                    "gui.ecera.gas.tank",
                                    Component.translatable("gui.ecera.gas.water"),
                                    menu.waterMb(),
                                    WaterGasEngine.WATER_TANK_CAPACITY_MB)),
                    screenX,
                    screenY);
        } else if (inside(relMouseX, relMouseY, 106, 20, 20, 54)) {
            c.renderTooltip(
                    List.of(
                            Component.translatable(
                                    "gui.ecera.gas.tank",
                                    Component.translatable("gui.ecera.gas.water_gas"),
                                    menu.waterGasMb(),
                                    WaterGasEngine.GAS_TANK_CAPACITY_MB)),
                    screenX,
                    screenY);
        } else if (inside(relMouseX, relMouseY, 84, 22, 14, 14)) {
            Component solarTip =
                    menu.isSolarActive()
                            ? Component.translatable(
                                    "gui.ecera.gas.solar_active",
                                    WaterGasEngine.formatSolarRateDeci(
                                            menu.effectiveSolarDeciEuPerTick()))
                            : Component.translatable("gui.ecera.gas.solar_inactive");
            c.renderTooltip(List.of(solarTip), screenX, screenY);
        } else if (inside(relMouseX, relMouseY, 62, 65, 14, 14)) {
            c.renderTooltip(
                    List.of(
                            Component.translatable(
                                    "gui.ecera.giant.eu_stored",
                                    menu.storedEu(),
                                    menu.energyCapacity())),
                    screenX,
                    screenY);
        }
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
