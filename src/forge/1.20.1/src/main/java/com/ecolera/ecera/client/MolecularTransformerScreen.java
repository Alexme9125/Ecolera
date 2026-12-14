package com.ecolera.ecera.client;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.solar.MolecularTransformerMenu;
import com.machinera.mhera.gui.DeviceScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Forge 1.20.1 GUI screen for the Molecular Transformer (220x193, vertical progress fill + LCD telemetry). */
public final class MolecularTransformerScreen extends DeviceScreen<MolecularTransformerMenu> {

    private static final ResourceLocation TEXTURE =
            EceraBridgePlatform.rl("textures/gui/molecular_transformer.png");

    public MolecularTransformerScreen(
            MolecularTransformerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 220;
        this.imageHeight = 193;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 30;
        this.inventoryLabelY = 100;
    }

    @Override
    protected void renderPanel(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.renderPanel(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (mouseX >= leftPos + 23 && mouseX < leftPos + 33 && mouseY >= topPos + 47 && mouseY < topPos + 62) {
            java.util.List<Component> lines = java.util.List.of(
                    Component.translatable("jade.ecera.fe", menu.energyUsed(), menu.totalFe()),
                    Component.translatable("gui.ecera.mt.input_fe", menu.lastTickPower()),
                    Component.translatable("gui.ecera.mt.buffered", menu.pendingFe()));
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        int filled = menu.scaledProgress(15);
        if (filled > 0) {
            graphics.blit(TEXTURE, leftPos + 23, topPos + 47, 224, 0, 10, filled);
        } else {
            graphics.blit(TEXTURE, leftPos + 23, topPos + 47, 224, 18, 10, 15);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0x303846, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x303846, false);

        graphics.pose().pushPose();
        graphics.pose().scale(0.8f, 0.8f, 1.0f);
        int x = (int) (56 / 0.8f);
        ItemStack inStack = menu.inputStack();
        if (menu.isOutputBlocked()) {
            graphics.drawString(
                    font,
                    Component.translatable("gui.ecera.mt.output_full"),
                    x,
                    (int) (28 / 0.8f),
                    0xFFAA44,
                    false);
        } else if (!menu.isWorking()) {
            graphics.drawString(
                    font,
                    Component.translatable("gui.ecera.mt.idle"),
                    x,
                    (int) (28 / 0.8f),
                    0xA8C0D0,
                    false);
        } else {
            Component inName =
                    inStack.isEmpty() ? Component.literal("-") : inStack.getHoverName();
            graphics.drawString(
                    font,
                    Component.translatable("gui.ecera.mt.input", inName),
                    x,
                    (int) (26 / 0.8f),
                    0xD0E4F0,
                    false);
            graphics.drawString(
                    font,
                    Component.translatable("gui.ecera.mt.energy", menu.totalFe()),
                    x,
                    (int) (40 / 0.8f),
                    0x8DF0FF,
                    false);
            graphics.drawString(
                    font,
                    Component.translatable("gui.ecera.mt.input_fe", menu.lastTickPower()),
                    x,
                    (int) (54 / 0.8f),
                    0x7FFFB0,
                    false);
            graphics.drawString(
                    font,
                    Component.translatable("gui.ecera.mt.progress", menu.progressPercent()),
                    x,
                    (int) (68 / 0.8f),
                    0xFFFFFF,
                    false);
        }
        graphics.pose().popPose();
    }
}
