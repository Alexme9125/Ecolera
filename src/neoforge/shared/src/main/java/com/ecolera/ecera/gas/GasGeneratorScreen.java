package com.ecolera.ecera.gas;

import com.ecolera.ecera.giant.EceraCanvas;
import com.ecolera.ecera.giant.EceraScreenBase;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** GUI screen for {@code ecera:gas_generator} ({@code gas_generator.png}, 176x166). */
public final class GasGeneratorScreen extends EceraScreenBase<GasGeneratorMenu> {

    private static final String TEX = "textures/gui/gas_generator.png";

    public GasGeneratorScreen(GasGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
    }

    @Override
    protected void drawBackground(EceraCanvas c, int relMouseX, int relMouseY) {
        c.blit(TEX, 0, 0, 0, 0, 176, 166);

        // Gas tank [20, 22, 16, 50]
        int tankCap = Math.max(1, menu.tankCapacityMb());
        int gasH = (int) Math.min(50L, ((long) menu.gasMb() * 50L) / tankCap);
        int fluidRegId = menu.storedFluidRegistryId();
        if (gasH > 0 && fluidRegId > 0) {
            c.drawFluid(fluidRegId, 20, 22 + (50 - gasH), 16, gasH);
        }
        c.blit(TEX, 20, 22, 180, 36, 16, 50);

        // Flame [76, 36, 14, 14]
        if (menu.isMachineActive()) {
            c.blit(TEX, 76, 36, 180, 0, 14, 14);
        }

        // EU bar [98, 24, 24, 14]
        int euCap = Math.max(1, menu.euCapacity());
        int euW = (int) Math.min(24L, ((long) menu.storedEu() * 24L) / euCap);
        if (euW > 0) {
            c.blit(TEX, 98, 24, 180, 18, euW, 14);
        }
    }

    @Override
    protected void drawLabels(EceraCanvas c, int relMouseX, int relMouseY) {
        c.drawCenteredText(title, 88, 6, 0xFF39424F);

        // LCD readout [72, 54, 86, 22]
        String fuelLabel = menu.storedFluidDisplayName().getString();
        c.drawScaledText(fuelLabel, 75, 57, 0.72F, 0xFF7CEEFF);
        c.drawScaledText(
                menu.generatingEuPerTick() + " EU/t  (" + tierLabel(menu.outputTier()) + ")",
                75,
                66,
                0.72F,
                0xFFA4F9C8);
    }

    @Override
    protected void drawTooltips(
            EceraCanvas c, int relMouseX, int relMouseY, int screenX, int screenY) {
        if (relMouseX >= 18 && relMouseX < 38 && relMouseY >= 20 && relMouseY < 74) {
            c.renderTooltip(
                    List.of(
                            Component.translatable(
                                    "gui.ecera.gas.tank",
                                    menu.storedFluidDisplayName(),
                                    menu.gasMb(),
                                    menu.tankCapacityMb())),
                    screenX,
                    screenY);
        } else if (relMouseX >= 98 && relMouseX < 122 && relMouseY >= 24 && relMouseY < 38) {
            c.renderTooltip(
                    List.of(
                            Component.translatable(
                                    "gui.ecera.giant.eu_stored",
                                    menu.storedEu(),
                                    menu.euCapacity()),
                            Component.translatable(
                                    "gui.ecera.gas.output", menu.generatingEuPerTick())),
                    screenX,
                    screenY);
        }
    }

    private static String tierLabel(int tier) {
        return switch (tier) {
            case 1 -> "LV";
            case 2 -> "MV";
            case 3 -> "HV";
            case 4 -> "EV";
            case 5 -> "IV";
            default -> "T" + tier;
        };
    }
}
