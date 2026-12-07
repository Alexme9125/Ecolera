package com.ecolera.ecera.client;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.kinetic.AdvancedKineticBlockEntity;
import com.ecolera.ecera.kinetic.AdvancedKineticMenu;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** Forge 1.20.1 GUI screen for the 6 Advanced Wind &amp; Water Kinetic Generators (176x166). */
public final class AdvancedKineticScreen extends AbstractContainerScreen<AdvancedKineticMenu> {

    private static final ResourceLocation TEXTURE =
            EceraBridgePlatform.rl("textures/gui/kinetic_generator.png");

    public AdvancedKineticScreen(AdvancedKineticMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 73;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        // Tier badge at (134, 18)
        int badgeY =
                switch (menu.tierSpec().badgeVariant()) {
                    case 1 -> 46;
                    case 2 -> 60;
                    default -> 32;
                };
        graphics.blit(TEXTURE, leftPos + 134, topPos + 18, 180, badgeY, 34, 12);

        // Rotor durability bar at (52, 48, 72x7)
        if (menu.hasRotor()) {
            double pct = menu.rotorLifePercent();
            int fillW = (int) Math.round((pct / 100.0) * 72.0);
            int barY = pct > 50.0 ? 0 : (pct > 20.0 ? 10 : 20);
            if (fillW > 0) {
                graphics.blit(TEXTURE, leftPos + 52, topPos + 48, 180, barY, Math.min(72, fillW), 7);
            }
        }

        // Status icon at (18, 24)
        if (menu.statusCode() == AdvancedKineticBlockEntity.STATUS_OVERWIND) {
            graphics.blit(TEXTURE, leftPos + 18, topPos + 24, 194, 76, 12, 12);
        } else if (menu.currentKu() > 0) {
            graphics.blit(TEXTURE, leftPos + 18, topPos + 24, 180, 76, 12, 12);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0x303846, false);

        graphics.pose().pushPose();
        graphics.pose().scale(0.75f, 0.75f, 1.0f);
        int x = (int) (20 / 0.75f);
        Component line1 =
                switch (menu.statusCode()) {
                    case AdvancedKineticBlockEntity.STATUS_NO_ROTOR ->
                            Component.translatable("gui.ecera.kinetic.no_rotor");
                    case AdvancedKineticBlockEntity.STATUS_OBSTRUCTED ->
                            Component.translatable("gui.ecera.kinetic.obstructed");
                    case AdvancedKineticBlockEntity.STATUS_NO_WATER ->
                            Component.translatable("gui.ecera.kinetic.no_water");
                    case AdvancedKineticBlockEntity.STATUS_OVERWIND ->
                            Component.translatable("gui.ecera.kinetic.overwind");
                    default ->
                            Component.translatable(
                                    menu.isWater()
                                            ? "gui.ecera.kinetic.water"
                                            : "gui.ecera.kinetic.wind",
                                    menu.windOrFlow());
                };
        int c1 =
                menu.statusCode() == AdvancedKineticBlockEntity.STATUS_OVERWIND
                        ? 0xFF6644
                        : 0x8DF0FF;
        graphics.drawString(font, line1, x, (int) (61 / 0.75f), c1, false);

        Component line2 =
                Component.translatable("gui.ecera.kinetic.output", menu.currentKu())
                        .append("  ")
                        .append(
                                Component.translatable(
                                        "gui.ecera.kinetic.rotor_life",
                                        String.format(Locale.ROOT, "%.1f", menu.rotorLifePercent()),
                                        String.format(
                                                Locale.ROOT, "%.1f", menu.rotorRemainingHours())));
        graphics.drawString(font, line2, x, (int) (70 / 0.75f), 0x7FFFB0, false);
        graphics.pose().popPose();
    }
}
