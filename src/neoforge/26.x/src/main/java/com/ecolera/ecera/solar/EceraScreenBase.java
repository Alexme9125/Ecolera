package com.ecolera.ecera.solar;

import com.ecolera.ecera.Ecolera;
import com.machinera.mhera.gui.DeviceScreen;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** NeoForge 26.x container screen adapter wrapping Machinera's {@link DeviceScreen}. */
public abstract class EceraScreenBase<M extends AbstractContainerMenu> extends DeviceScreen<M> {

    private static final Map<String, Identifier> TEXTURES = new HashMap<>();

    protected EceraScreenBase(
            M menu, Inventory inventory, Component title, int width, int height) {
        super(menu, inventory, title, width, height);
    }

    /** Paints the background atlas and dynamic gauges in panel-local coordinates. */
    protected abstract void drawBackground(
            EceraGuiCanvas canvas, int relMouseX, int relMouseY, float partialTick);

    /** Paints title/status labels in panel-local coordinates after slots render. */
    protected void drawForeground(EceraGuiCanvas canvas, int relMouseX, int relMouseY) {}

    /** Returns custom hover tooltip lines for panel-local coordinates, or empty for default. */
    protected List<Component> hoverTooltip(int relMouseX, int relMouseY) {
        return List.of();
    }

    /** Handles custom mouse clicks in panel-local coordinates; returns {@code true} if consumed. */
    protected boolean handleClick(int relMouseX, int relMouseY, int button) {
        return false;
    }

    @Override
    public void extractContents(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        drawBackground(
                canvas(graphics, font, leftPos, topPos),
                mouseX - leftPos,
                mouseY - topPos,
                partialTick);
        super.extractContents(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        drawForeground(canvas(graphics, font, 0, 0), mouseX - leftPos, mouseY - topPos);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        boolean hoveringItem = hoveredSlot != null && hoveredSlot.hasItem();
        if (!hoveringItem) {
            var custom = hoverTooltip(mouseX - leftPos, mouseY - topPos);
            if (custom != null && !custom.isEmpty()) {
                graphics.setComponentTooltipForNextFrame(font, custom, mouseX, mouseY);
                return;
            }
        }
        super.extractTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected boolean panelMouseClicked(MouseButtonEvent event, boolean twice) {
        if (handleClick(
                (int) Math.floor(event.x() - leftPos),
                (int) Math.floor(event.y() - topPos),
                event.button())) {
            return true;
        }
        return super.panelMouseClicked(event, twice);
    }

    private static Identifier guiTexture(String guiName) {
        return TEXTURES.computeIfAbsent(
                guiName,
                name ->
                        Identifier.fromNamespaceAndPath(
                                Ecolera.MOD_ID, "textures/gui/" + name + ".png"));
    }

    private static EceraGuiCanvas canvas(
            GuiGraphicsExtractor g, Font font, int originX, int originY) {
        return new EceraGuiCanvas() {
            @Override
            public void blit(
                    String guiName,
                    int x,
                    int y,
                    int u,
                    int v,
                    int width,
                    int height,
                    int textureWidth,
                    int textureHeight) {
                if (width <= 0 || height <= 0) {
                    return;
                }
                g.blit(
                        RenderPipelines.GUI_TEXTURED,
                        guiTexture(guiName),
                        originX + x,
                        originY + y,
                        (float) u,
                        (float) v,
                        width,
                        height,
                        textureWidth,
                        textureHeight);
            }

            @Override
            public void fill(int x1, int y1, int x2, int y2, int argb) {
                g.fill(originX + x1, originY + y1, originX + x2, originY + y2, argb);
            }

            @Override
            public void text(Component text, int x, int y, int color, boolean shadow) {
                g.text(
                        font,
                        text,
                        originX + x,
                        originY + y,
                        EceraGuiCanvas.opaqueColor(color),
                        shadow);
            }

            @Override
            public void centeredText(
                    Component text, int centerX, int y, int color, boolean shadow) {
                g.text(
                        font,
                        text,
                        originX + centerX - font.width(text) / 2,
                        originY + y,
                        EceraGuiCanvas.opaqueColor(color),
                        shadow);
            }

            @Override
            public int textWidth(Component text) {
                return font.width(text);
            }

            @Override
            public String trimWidth(String raw, int maxWidth) {
                if (maxWidth <= 0 || font.width(raw) <= maxWidth) {
                    return raw;
                }
                return font.plainSubstrByWidth(raw, Math.max(1, maxWidth - 6)) + "…";
            }

            @Override
            public void tooltip(List<Component> lines, int screenX, int screenY) {
                g.setComponentTooltipForNextFrame(font, lines, screenX, screenY);
            }
        };
    }
}
