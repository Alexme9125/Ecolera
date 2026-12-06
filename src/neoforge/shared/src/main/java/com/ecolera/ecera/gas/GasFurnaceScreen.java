package com.ecolera.ecera.gas;

import com.ecolera.ecera.common.gas.GasFuelSpec;
import com.ecolera.ecera.giant.EceraCanvas;
import com.ecolera.ecera.giant.EceraScreenBase;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** GUI screen for {@code ecera:gas_furnace} ({@code gas_furnace.png}, 176x166). */
public final class GasFurnaceScreen extends EceraScreenBase<GasFurnaceMenu> {

    private static final String TEX = "textures/gui/gas_furnace.png";

    public GasFurnaceScreen(GasFurnaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
    }

    @Override
    protected void drawBackground(EceraCanvas c, int relMouseX, int relMouseY) {
        c.blit(TEX, 0, 0, 0, 0, 176, 166);

        // Gas tank [16, 22, 16, 50]
        int tankCap = Math.max(1, menu.tankCapacityMb());
        int gasH = (int) Math.min(50L, ((long) menu.gasMb() * 50L) / tankCap);
        int fluidRegId = menu.storedFluidRegistryId();
        if (gasH > 0 && fluidRegId > 0) {
            c.drawFluid(fluidRegId, 16, 22 + (50 - gasH), 16, gasH);
        }
        c.blit(TEX, 16, 22, 180, 36, 16, 50);

        // Blue gas flame [68, 41, 14, 14]
        if (menu.isMachineActive()) {
            c.blit(TEX, 68, 41, 180, 0, 14, 14);
        }

        // Progress arrow [90, 36, 24, 15]
        int arrowW = (menu.progressPermille() * 24) / 1000;
        if (arrowW > 0) {
            c.blit(TEX, 90, 36, 180, 18, arrowW, 15);
        }
    }

    @Override
    protected void drawLabels(EceraCanvas c, int relMouseX, int relMouseY) {
        c.drawCenteredText(title, 88, 6, 0xFF39424F);
    }

    @Override
    protected void drawTooltips(
            EceraCanvas c, int relMouseX, int relMouseY, int screenX, int screenY) {
        if (relMouseX >= 14 && relMouseX < 34 && relMouseY >= 20 && relMouseY < 74) {
            c.renderTooltip(
                    List.of(
                            Component.translatable(
                                    "gui.ecera.gas.tank",
                                    menu.storedFluidDisplayName(),
                                    menu.gasMb(),
                                    menu.tankCapacityMb())),
                    screenX,
                    screenY);
        }
    }

    static Component fuelName(GasFuelSpec fuel) {
        return fuel == null
                ? Component.translatable("gui.ecera.gas.empty")
                : Component.translatable(fuel.displayNameKey());
    }
}
