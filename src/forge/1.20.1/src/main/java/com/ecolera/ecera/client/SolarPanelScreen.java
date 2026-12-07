package com.ecolera.ecera.client;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.common.solar.SkyCondition;
import com.ecolera.ecera.solar.SolarPanelMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** Forge 1.20.1 GUI screen for the 4 high-tier Solar Panels (194x168, sun/moon/rain/none icons + energy bar). */
public final class SolarPanelScreen extends AbstractContainerScreen<SolarPanelMenu> {

    private static final ResourceLocation TEXTURE =
            EceraBridgePlatform.rl("textures/gui/solar_panel.png");

    public SolarPanelScreen(SolarPanelMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 194;
        this.imageHeight = 168;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 17;
        this.inventoryLabelY = 74;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(24, 32, 14, 14, mouseX, mouseY)) {
            String key =
                    switch (menu.skyCondition()) {
                        case DAY -> "gui.ecera.solar.day";
                        case NIGHT -> "gui.ecera.solar.night";
                        case RAIN -> "gui.ecera.solar.rain";
                        case NONE -> "gui.ecera.solar.blocked";
                    };
            graphics.renderTooltip(font, Component.translatable(key), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        int energyW = menu.scaledEnergy(24);
        if (energyW > 0) {
            graphics.blit(TEXTURE, leftPos + 46, topPos + 25, 196, 0, energyW, 14);
        }

        SkyCondition cond = menu.skyCondition();
        int spriteY =
                switch (cond) {
                    case DAY -> 16;
                    case NIGHT -> 32;
                    case RAIN -> 48;
                    case NONE -> 64;
                };
        graphics.blit(TEXTURE, leftPos + 24, topPos + 32, 196, spriteY, 14, 14);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0x303846, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x303846, false);

        graphics.pose().pushPose();
        graphics.pose().scale(0.75f, 0.75f, 1.0f);
        int x = (int) (76 / 0.75f);
        graphics.drawString(
                font,
                Component.translatable("gui.ecera.solar.storage", menu.storedEu(), menu.maxStorageEu()),
                x,
                (int) (24 / 0.75f),
                0x8DF0FF,
                false);
        graphics.drawString(
                font,
                Component.translatable("gui.ecera.solar.generating", menu.generatingEu()),
                x,
                (int) (35 / 0.75f),
                0x7FFFB0,
                false);
        graphics.drawString(
                font,
                Component.translatable("gui.ecera.solar.max_output", menu.maxOutputEu(), menu.tier()),
                x,
                (int) (46 / 0.75f),
                0xD0E4F0,
                false);
        graphics.pose().popPose();
    }
}
