package com.ecolera.ecera.client;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.CultureIncubatorEngine;
import com.ecolera.ecera.common.gas.GasFuelSpec;
import com.ecolera.ecera.common.gas.GasFurnaceEngine;
import com.ecolera.ecera.common.gas.GasGeneratorEngine;
import com.ecolera.ecera.common.gas.OrganicFermenterEngine;
import com.ecolera.ecera.common.gas.WaterGasEngine;
import com.ecolera.ecera.gas.CultureIncubatorMenu;
import com.ecolera.ecera.gas.GasFurnaceMenu;
import com.ecolera.ecera.gas.GasGeneratorMenu;
import com.ecolera.ecera.gas.OrganicFermenterMenu;
import com.ecolera.ecera.gas.WaterGasMachineMenu;
import com.machinera.mhera.gui.DeviceScreen;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;

/** All five pixel-aligned GUI screens for the Water Gas, Natural Gas, and Biogas machines. */
public final class GasScreens {

    private static final int COLOR_WATER = 0xCC2C88E6;
    private static final int COLOR_WATER_GAS = EceraIds.WATER_GAS_TINT_ARGB;
    private static final int COLOR_NATURAL_GAS = EceraIds.NATURAL_GAS_TINT_ARGB;
    private static final int COLOR_CULTURE = EceraIds.CULTURE_MEDIUM_TINT_ARGB;
    private static final int COLOR_BIOGAS = 0xE07CB848;
    private static final int COLOR_HYDROGEN = 0xD8B8E6FF;

    private GasScreens() {}

    private static int fuelColor(Fluid fluid) {
        return fluidColor(fluid, COLOR_WATER_GAS);
    }

    private static int fluidColor(Fluid fluid, int fallbackColor) {
        if (fluid == null || fluid == Fluids.EMPTY) {
            return fallbackColor;
        }
        String fid = EceraBridgePlatform.fluidId(fluid);
        if (EceraIds.MINECRAFT_WATER_ID.equals(fid)) {
            return COLOR_WATER;
        }
        if (EceraIds.WATER_GAS_ID.equals(fid)) {
            return COLOR_WATER_GAS;
        }
        if (EceraIds.NATURAL_GAS_ID.equals(fid)) {
            return COLOR_NATURAL_GAS;
        }
        if (EceraIds.CULTURE_MEDIUM_ID.equals(fid)) {
            return COLOR_CULTURE;
        }
        if (EceraIds.MHERA_BIOGAS_ID.equals(fid)) {
            return COLOR_BIOGAS;
        }
        if (EceraIds.MHERA_HYDROGEN_ID.equals(fid)) {
            return COLOR_HYDROGEN;
        }
        int tint = IClientFluidTypeExtensions.of(fluid).getTintColor();
        return tint == 0xFFFFFFFF || tint == 0 ? 0xD04EC8E8 : tint;
    }

    private static void drawFluidBar(
            PoseStack poseStack, int x, int y, int w, int h, int amount, int cap, int argb) {
        if (amount <= 0 || cap <= 0) {
            return;
        }
        int filled = (int) Math.min(h, Math.max(1L, ((long) amount * h) / cap));
        GuiComponent.fill(poseStack, x, y + h - filled, x + w, y + h, argb);
    }

    // ---- 1. Water Gas Machine Screen (176x180) ----
    public static final class WaterGasScreen extends DeviceScreen<WaterGasMachineMenu> {
        private static final ResourceLocation TEX =
                EceraBridgePlatform.rl("textures/gui/water_gas_machine.png");

        public WaterGasScreen(WaterGasMachineMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
            this.imageWidth = 176;
            this.imageHeight = 180;
            this.titleLabelX = 8;
            this.titleLabelY = 6;
            this.inventoryLabelX = 8;
            this.inventoryLabelY = 86;
        }

        @Override
        protected void renderPanel(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
            renderBackground(poseStack);
            super.renderPanel(poseStack, mouseX, mouseY, partialTick);
            renderTooltip(poseStack, mouseX, mouseY);
            if (isHovering(14, 22, 16, 50, mouseX, mouseY)) {
                renderTooltip(
                        poseStack,
                        Component.translatable(
                                "gui.ecera.gas.tank",
                                menu.inputFluidDisplayName(),
                                menu.waterMb(),
                                WaterGasEngine.WATER_TANK_CAPACITY_MB),
                        mouseX,
                        mouseY);
            } else if (isHovering(108, 22, 16, 50, mouseX, mouseY)) {
                renderTooltip(
                        poseStack,
                        Component.translatable(
                                "gui.ecera.gas.tank",
                                menu.outputFluidDisplayName(),
                                menu.waterGasMb(),
                                WaterGasEngine.GAS_TANK_CAPACITY_MB),
                        mouseX,
                        mouseY);
            } else if (isHovering(84, 22, 14, 14, mouseX, mouseY)) {
                Component solarTip =
                        menu.isSolarActive()
                                ? Component.translatable(
                                        "gui.ecera.gas.solar_active",
                                        WaterGasEngine.formatSolarRateDeci(
                                                menu.effectiveSolarDeciFePerTick()))
                                : Component.translatable("gui.ecera.gas.solar_inactive");
                renderTooltip(poseStack, solarTip, mouseX, mouseY);
            }
        }

        @Override
        protected void renderBg(PoseStack poseStack, float partialTick, int mouseX, int mouseY) {
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            RenderSystem.setShaderTexture(0, TEX);
            blit(poseStack, leftPos, topPos, 0, 0, imageWidth, imageHeight);

            drawFluidBar(
                    poseStack,
                    leftPos + 14,
                    topPos + 22,
                    16,
                    50,
                    menu.waterMb(),
                    WaterGasEngine.WATER_TANK_CAPACITY_MB,
                    fluidColor(menu.inputFluid(), COLOR_WATER));
            drawFluidBar(
                    poseStack,
                    leftPos + 108,
                    topPos + 22,
                    16,
                    50,
                    menu.waterGasMb(),
                    WaterGasEngine.GAS_TANK_CAPACITY_MB,
                    fluidColor(menu.outputFluid(), COLOR_WATER_GAS));

            RenderSystem.setShaderTexture(0, TEX);
            blit(poseStack, leftPos + 14, topPos + 22, 180, 68, 16, 50);
            blit(poseStack, leftPos + 108, topPos + 22, 180, 68, 16, 50);

            int prog = menu.progressPx();
            if (prog > 0) {
                blit(poseStack, leftPos + 60, topPos + 46, 180, 0, prog, 15);
            }
            int boltH = (int) Math.min(14L, ((long) menu.storedFe() * 14L) / menu.capacityFe());
            if (boltH > 0) {
                blit(
                        poseStack,
                        leftPos + 62,
                        topPos + 65 + (14 - boltH),
                        180,
                        18 + (14 - boltH),
                        14,
                        boltH);
            }
            blit(
                    poseStack,
                    leftPos + 84,
                    topPos + 22,
                    180,
                    menu.isSolarActive() ? 34 : 50,
                    14,
                    14);
        }
    }

    // ---- 2. Gas Furnace Screen (176x166) ----
    public static final class GasFurnaceScreen extends DeviceScreen<GasFurnaceMenu> {
        private static final ResourceLocation TEX =
                EceraBridgePlatform.rl("textures/gui/gas_furnace.png");

        public GasFurnaceScreen(GasFurnaceMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
            this.imageWidth = 176;
            this.imageHeight = 166;
            this.titleLabelX = 8;
            this.titleLabelY = 6;
            this.inventoryLabelX = 8;
            this.inventoryLabelY = 73;
        }

        @Override
        protected void renderPanel(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
            renderBackground(poseStack);
            super.renderPanel(poseStack, mouseX, mouseY, partialTick);
            renderTooltip(poseStack, mouseX, mouseY);
            if (isHovering(16, 22, 16, 50, mouseX, mouseY)) {
                renderTooltip(
                        poseStack,
                        Component.translatable(
                                "gui.ecera.gas.tank",
                                menu.storedFluidDisplayName(),
                                menu.gasMb(),
                                menu.tankCapacityMb()),
                        mouseX,
                        mouseY);
            }
        }

        @Override
        protected void renderBg(PoseStack poseStack, float partialTick, int mouseX, int mouseY) {
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            RenderSystem.setShaderTexture(0, TEX);
            blit(poseStack, leftPos, topPos, 0, 0, imageWidth, imageHeight);

            drawFluidBar(
                    poseStack,
                    leftPos + 16,
                    topPos + 22,
                    16,
                    50,
                    menu.gasMb(),
                    menu.tankCapacityMb(),
                    fuelColor(menu.storedFluid()));

            RenderSystem.setShaderTexture(0, TEX);
            blit(poseStack, leftPos + 16, topPos + 22, 180, 36, 16, 50);

            if (menu.isActive()) {
                blit(poseStack, leftPos + 68, topPos + 41, 180, 0, 14, 14);
            }
            int prog = menu.progressPx();
            if (prog > 0) {
                blit(poseStack, leftPos + 90, topPos + 36, 180, 18, prog, 15);
            }
        }
    }

    // ---- 3. Gas Generator Screen (176x166) ----
    public static final class GasGeneratorScreen extends DeviceScreen<GasGeneratorMenu> {
        private static final ResourceLocation TEX =
                EceraBridgePlatform.rl("textures/gui/gas_generator.png");

        public GasGeneratorScreen(GasGeneratorMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
            this.imageWidth = 176;
            this.imageHeight = 166;
            this.titleLabelX = 8;
            this.titleLabelY = 6;
            this.inventoryLabelX = 8;
            this.inventoryLabelY = 73;
        }

        @Override
        protected void renderPanel(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
            renderBackground(poseStack);
            super.renderPanel(poseStack, mouseX, mouseY, partialTick);
            renderTooltip(poseStack, mouseX, mouseY);
            if (isHovering(20, 22, 16, 50, mouseX, mouseY)) {
                renderTooltip(
                        poseStack,
                        Component.translatable(
                                "gui.ecera.gas.tank",
                                menu.storedFluidDisplayName(),
                                menu.gasMb(),
                                menu.tankCapacityMb()),
                        mouseX,
                        mouseY);
            }
        }

        @Override
        protected void renderBg(PoseStack poseStack, float partialTick, int mouseX, int mouseY) {
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            RenderSystem.setShaderTexture(0, TEX);
            blit(poseStack, leftPos, topPos, 0, 0, imageWidth, imageHeight);

            drawFluidBar(
                    poseStack,
                    leftPos + 20,
                    topPos + 22,
                    16,
                    50,
                    menu.gasMb(),
                    menu.tankCapacityMb(),
                    fuelColor(menu.storedFluid()));

            RenderSystem.setShaderTexture(0, TEX);
            blit(poseStack, leftPos + 20, topPos + 22, 180, 36, 16, 50);

            if (menu.isActive()) {
                blit(poseStack, leftPos + 76, topPos + 36, 180, 0, 14, 14);
            }
            int feW =
                    (int)
                            Math.min(
                                    24L,
                                    ((long) menu.storedFe() * 24L)
                                            / Math.max(1L, menu.bufferCapacity()));
            if (feW > 0) {
                blit(poseStack, leftPos + 98, topPos + 24, 180, 18, feW, 14);
            }
        }

        @Override
        protected void renderLabels(PoseStack poseStack, int mouseX, int mouseY) {
            font.draw(poseStack, title, titleLabelX, titleLabelY, 0x303846);
            poseStack.pushPose();
            poseStack.scale(0.7f, 0.7f, 1.0f);
            int x = (int) (75 / 0.7f);
            font.draw(
                    poseStack,
                    Component.translatable("gui.ecera.gas.fuel", menu.storedFluidDisplayName()),
                    x,
                    (int) (57 / 0.7f),
                    0x8DF0FF);
            font.draw(
                    poseStack,
                    Component.translatable("gui.ecera.gas.output", menu.generatingFe()),
                    x,
                    (int) (66 / 0.7f),
                    0x7FFFB0);
            poseStack.popPose();
        }
    }

    // ---- 4. Culture Incubator Screen (176x180) ----
    public static final class CultureIncubatorScreen extends DeviceScreen<CultureIncubatorMenu> {
        private static final ResourceLocation TEX =
                EceraBridgePlatform.rl("textures/gui/culture_incubator.png");

        public CultureIncubatorScreen(CultureIncubatorMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
            this.imageWidth = 176;
            this.imageHeight = 180;
            this.titleLabelX = 8;
            this.titleLabelY = 6;
            this.inventoryLabelX = 8;
            this.inventoryLabelY = 86;
        }

        @Override
        protected void renderPanel(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
            renderBackground(poseStack);
            super.renderPanel(poseStack, mouseX, mouseY, partialTick);
            renderTooltip(poseStack, mouseX, mouseY);
            if (isHovering(14, 22, 16, 50, mouseX, mouseY)) {
                renderTooltip(
                        poseStack,
                        Component.translatable(
                                "gui.ecera.gas.tank",
                                menu.inputFluidDisplayName(),
                                menu.waterMb(),
                                CultureIncubatorEngine.WATER_TANK_CAPACITY_MB),
                        mouseX,
                        mouseY);
            } else if (isHovering(108, 22, 16, 50, mouseX, mouseY)) {
                renderTooltip(
                        poseStack,
                        Component.translatable(
                                "gui.ecera.gas.tank",
                                menu.outputFluidDisplayName(),
                                menu.cultureMb(),
                                CultureIncubatorEngine.CULTURE_TANK_CAPACITY_MB),
                        mouseX,
                        mouseY);
            }
        }

        @Override
        protected void renderBg(PoseStack poseStack, float partialTick, int mouseX, int mouseY) {
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            RenderSystem.setShaderTexture(0, TEX);
            blit(poseStack, leftPos, topPos, 0, 0, imageWidth, imageHeight);

            drawFluidBar(
                    poseStack,
                    leftPos + 14,
                    topPos + 22,
                    16,
                    50,
                    menu.waterMb(),
                    CultureIncubatorEngine.WATER_TANK_CAPACITY_MB,
                    fluidColor(menu.inputFluid(), COLOR_WATER));
            drawFluidBar(
                    poseStack,
                    leftPos + 108,
                    topPos + 22,
                    16,
                    50,
                    menu.cultureMb(),
                    CultureIncubatorEngine.CULTURE_TANK_CAPACITY_MB,
                    fluidColor(menu.outputFluid(), COLOR_CULTURE));

            RenderSystem.setShaderTexture(0, TEX);
            blit(poseStack, leftPos + 14, topPos + 22, 180, 36, 16, 50);
            blit(poseStack, leftPos + 108, topPos + 22, 180, 36, 16, 50);

            int prog = menu.progressPx();
            if (prog > 0) {
                blit(poseStack, leftPos + 64, topPos + 46, 180, 0, prog, 15);
            }
            int boltH = (int) Math.min(14L, ((long) menu.storedFe() * 14L) / menu.capacityFe());
            if (boltH > 0) {
                blit(
                        poseStack,
                        leftPos + 62,
                        topPos + 65 + (14 - boltH),
                        180,
                        18 + (14 - boltH),
                        14,
                        boltH);
            }
        }
    }

    // ---- 5. Organic Fermenter Screen (176x180) ----
    public static final class OrganicFermenterScreen extends DeviceScreen<OrganicFermenterMenu> {
        private static final ResourceLocation TEX =
                EceraBridgePlatform.rl("textures/gui/organic_fermenter.png");

        public OrganicFermenterScreen(OrganicFermenterMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
            this.imageWidth = 176;
            this.imageHeight = 180;
            this.titleLabelX = 8;
            this.titleLabelY = 6;
            this.inventoryLabelX = 8;
            this.inventoryLabelY = 86;
        }

        @Override
        protected void renderPanel(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
            renderBackground(poseStack);
            super.renderPanel(poseStack, mouseX, mouseY, partialTick);
            renderTooltip(poseStack, mouseX, mouseY);
            if (isHovering(14, 22, 16, 50, mouseX, mouseY)) {
                renderTooltip(
                        poseStack,
                        Component.translatable(
                                "gui.ecera.gas.tank",
                                menu.inputFluidDisplayName(),
                                menu.cultureMb(),
                                OrganicFermenterEngine.CULTURE_TANK_CAPACITY_MB),
                        mouseX,
                        mouseY);
            } else if (isHovering(108, 22, 16, 50, mouseX, mouseY)) {
                renderTooltip(
                        poseStack,
                        Component.translatable(
                                "gui.ecera.gas.tank",
                                menu.outputFluidDisplayName(),
                                menu.biogasMb(),
                                OrganicFermenterEngine.BIOGAS_TANK_CAPACITY_MB),
                        mouseX,
                        mouseY);
            }
        }

        @Override
        protected void renderBg(PoseStack poseStack, float partialTick, int mouseX, int mouseY) {
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            RenderSystem.setShaderTexture(0, TEX);
            blit(poseStack, leftPos, topPos, 0, 0, imageWidth, imageHeight);

            drawFluidBar(
                    poseStack,
                    leftPos + 14,
                    topPos + 22,
                    16,
                    50,
                    menu.cultureMb(),
                    OrganicFermenterEngine.CULTURE_TANK_CAPACITY_MB,
                    fluidColor(menu.inputFluid(), COLOR_CULTURE));
            drawFluidBar(
                    poseStack,
                    leftPos + 108,
                    topPos + 22,
                    16,
                    50,
                    menu.biogasMb(),
                    OrganicFermenterEngine.BIOGAS_TANK_CAPACITY_MB,
                    fluidColor(menu.outputFluid(), COLOR_BIOGAS));

            RenderSystem.setShaderTexture(0, TEX);
            blit(poseStack, leftPos + 14, topPos + 22, 180, 36, 16, 50);
            blit(poseStack, leftPos + 108, topPos + 22, 180, 36, 16, 50);

            int prog = menu.progressPx();
            if (prog > 0) {
                blit(poseStack, leftPos + 64, topPos + 44, 180, 0, prog, 15);
            }
            int boltH = (int) Math.min(14L, ((long) menu.storedFe() * 14L) / menu.capacityFe());
            if (boltH > 0) {
                blit(
                        poseStack,
                        leftPos + 62,
                        topPos + 65 + (14 - boltH),
                        180,
                        18 + (14 - boltH),
                        14,
                        boltH);
            }
        }
    }
}
