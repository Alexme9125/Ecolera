package com.ecolera.ecera.solar;

import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.bridge.EceraEnergyHelper;
import com.ecolera.ecera.bridge.ForgeCompat;
import com.ecolera.ecera.common.solar.ChargeSink;
import com.ecolera.ecera.common.solar.SkyCondition;
import com.ecolera.ecera.common.solar.SolarPanelEngine;
import com.ecolera.ecera.common.solar.SolarTier;
import com.ecolera.ecera.common.solar.SolarTierSpec;
import com.ecolera.ecera.config.EceraConfig;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.power.EuBuffer;
import com.machinera.mhera.power.WorldEnergy;
import com.machinera.mhera.power.WorldPowerPort;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** BlockEntity for all 4 ASP 2 Solar Panels, wired to Machinera {@link WorldEnergy} and 4 charge slots. */
public class SolarPanelBlockEntity extends BlockEntity
        implements WorldPowerPort, EuBuffer, MenuProvider, EceraTelemetryProvider {

    public static final int CHARGE_SLOT_COUNT = 4;

    private final SolarTierSpec solarTierSpec;
    private final SolarPanelEngine engine;
    private long lastTick = Long.MIN_VALUE;

    private final ItemStackHandler chargeSlots =
            new ItemStackHandler(CHARGE_SLOT_COUNT) {
                @Override
                public int getSlotLimit(int slot) {
                    return 1;
                }

                @Override
                public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                    return EceraEnergyHelper.acceptsCharge(stack, engine.tier(), true);
                }

                @Override
                protected void onContentsChanged(int slot) {
                    setChanged();
                }
            };

    private LazyOptional<IItemHandler> itemHandlerCap = LazyOptional.of(() -> chargeSlots);

    private final ContainerData syncData =
            new ContainerData() {
                @Override
                public int get(int index) {
                    int stored = (int) Math.floor(engine.storage());
                    int max = engine.maxStorage();
                    return switch (index) {
                        case 0 -> stored & 0xFFFF;
                        case 1 -> (stored >>> 16) & 0xFFFF;
                        case 2 -> max & 0xFFFF;
                        case 3 -> (max >>> 16) & 0xFFFF;
                        case 4 -> engine.currentGenerating();
                        case 5 -> engine.skyCondition().ordinal();
                        case 6 -> engine.tier();
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {}

                @Override
                public int getCount() {
                    return 7;
                }
            };

    public SolarPanelBlockEntity(BlockPos pos, BlockState state) {
        this(
                SolarKineticRegistry.SOLAR_PANEL_BE.get(),
                pos,
                state,
                state.getBlock() instanceof SolarPanelBlock block
                        ? block.solarTierSpec()
                        : SolarTier.ADVANCED);
    }

    public SolarPanelBlockEntity(BlockPos pos, BlockState state, SolarTier solarTier) {
        this(SolarKineticRegistry.SOLAR_PANEL_BE.get(), pos, state, (SolarTierSpec) solarTier);
    }

    public SolarPanelBlockEntity(
            BlockEntityType<?> type,
            BlockPos pos,
            BlockState state,
            SolarTierSpec solarTierSpec) {
        super(type, pos, state);
        this.solarTierSpec = solarTierSpec != null ? solarTierSpec : SolarTier.ADVANCED;
        this.engine =
                new SolarPanelEngine(
                        configuredDayPower(this.solarTierSpec),
                        configuredNightPower(this.solarTierSpec),
                        configuredStorage(this.solarTierSpec),
                        configuredTier(this.solarTierSpec));
    }

    public static int configuredDayPower(SolarTierSpec spec) {
        SolarTier legacy = spec.legacyTier();
        if (legacy == SolarTier.ADVANCED) {
            return EceraConfig.advancedSolarGenDay();
        }
        if (legacy == SolarTier.HYBRID) {
            return EceraConfig.hybridSolarGenDay();
        }
        if (legacy == SolarTier.ULTIMATE_HYBRID) {
            return EceraConfig.ultimateSolarGenDay();
        }
        if (legacy == SolarTier.QUANTUM) {
            return EceraConfig.quantumSolarGenDay();
        }
        return spec.defaultDayPower();
    }

    public static int configuredNightPower(SolarTierSpec spec) {
        SolarTier legacy = spec.legacyTier();
        if (legacy == SolarTier.ADVANCED) {
            return EceraConfig.advancedSolarGenNight();
        }
        if (legacy == SolarTier.HYBRID) {
            return EceraConfig.hybridSolarGenNight();
        }
        if (legacy == SolarTier.ULTIMATE_HYBRID) {
            return EceraConfig.ultimateSolarGenNight();
        }
        if (legacy == SolarTier.QUANTUM) {
            return EceraConfig.quantumSolarGenNight();
        }
        return spec.defaultNightPower();
    }

    public static int configuredStorage(SolarTierSpec spec) {
        SolarTier legacy = spec.legacyTier();
        if (legacy == SolarTier.ADVANCED) {
            return EceraConfig.advancedSolarStorage();
        }
        if (legacy == SolarTier.HYBRID) {
            return EceraConfig.hybridSolarStorage();
        }
        if (legacy == SolarTier.ULTIMATE_HYBRID) {
            return EceraConfig.ultimateSolarStorage();
        }
        if (legacy == SolarTier.QUANTUM) {
            return EceraConfig.quantumSolarStorage();
        }
        return spec.defaultMaxStorage();
    }

    public static int configuredTier(SolarTierSpec spec) {
        SolarTier legacy = spec.legacyTier();
        if (legacy == SolarTier.ADVANCED) {
            return EceraConfig.advancedSolarTier();
        }
        if (legacy == SolarTier.HYBRID) {
            return EceraConfig.hybridSolarTier();
        }
        if (legacy == SolarTier.ULTIMATE_HYBRID) {
            return EceraConfig.ultimateSolarTier();
        }
        if (legacy == SolarTier.QUANTUM) {
            return EceraConfig.quantumSolarTier();
        }
        return spec.defaultTier();
    }

    public SolarTierSpec solarTierSpec() {
        return solarTierSpec;
    }

    public SolarTier solarTier() {
        SolarTier legacy = solarTierSpec.legacyTier();
        return legacy != null ? legacy : SolarTier.ADVANCED;
    }

    public SolarPanelEngine engine() {
        return engine;
    }

    public ItemStackHandler chargeSlots() {
        return chargeSlots;
    }

    public ContainerData syncData() {
        return syncData;
    }

    public Container dropInventory() {
        SimpleContainer drops = new SimpleContainer(CHARGE_SLOT_COUNT);
        for (int i = 0; i < CHARGE_SLOT_COUNT; i++) {
            drops.setItem(i, chargeSlots.getStackInSlot(i));
        }
        return drops;
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        lastTick = serverLevel.getGameTime();
        BlockPos above = worldPosition.above();
        boolean hasSky = serverLevel.dimensionType().hasSkyLight();
        boolean seesSky = hasSky && serverLevel.canSeeSky(above);
        boolean isDay = serverLevel.isDay();
        boolean isRaining = serverLevel.isRaining() || serverLevel.isThundering();
        Biome biome = serverLevel.getBiome(above).value();
        boolean canRain = ForgeCompat.biomeCanPrecipitate(biome, worldPosition);

        List<ChargeSink> sinks = new ArrayList<>(CHARGE_SLOT_COUNT);
        for (int i = 0; i < CHARGE_SLOT_COUNT; i++) {
            final int slotIdx = i;
            ItemStack stack = chargeSlots.getStackInSlot(slotIdx);
            if (!stack.isEmpty()) {
                sinks.add(
                        (offer, tier) ->
                                EceraEnergyHelper.chargeStack(
                                        chargeSlots.getStackInSlot(slotIdx), offer, tier, true));
            }
        }
        double before = engine.storage();
        double charged = engine.tick(hasSky, seesSky, isDay, isRaining, canRain, sinks);
        if (charged > 0.0 || engine.storage() != before) {
            setChanged();
        }
    }

    // ---- WorldEnergy / WorldPowerPort / EuBuffer ----

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) {
            WorldEnergy.connect(this);
        }
    }

    @Override
    public void onChunkUnloaded() {
        WorldEnergy.disconnect(this);
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        WorldEnergy.disconnect(this);
        super.setRemoved();
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemHandlerCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemHandlerCap = LazyOptional.of(() -> chargeSlots);
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(
            @NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return itemHandlerCap.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public boolean ranThisTick(ServerLevel level) {
        return lastTick == level.getGameTime();
    }

    @Override
    public EnergyGraph.Ports energyPorts() {
        return EceraEnergyHelper.ALL_OUTPUT_PORTS;
    }

    @Override
    public boolean source() {
        return true;
    }

    @Override
    public double offer() {
        return engine.offeredEnergy();
    }

    @Override
    public int packetsPerTick() {
        return 1;
    }

    @Override
    public double draw(double amount) {
        double drawn = engine.drawEnergy(amount);
        if (drawn > 0.0) {
            setChanged();
        }
        return drawn;
    }

    @Override
    public double packetLimit() {
        return engine.packetSize();
    }

    @Override
    public EuBuffer.Reading bufferedEu() {
        return new EuBuffer.Reading(engine.storage(), engine.maxStorage());
    }

    // ---- NBT & MenuProvider ----

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble("Storage", engine.storage());
        tag.putInt("SkyCondition", engine.skyCondition().ordinal());
        tag.putInt("TickCounter", engine.tickCounter());
        tag.put("ChargeSlots", chargeSlots.serializeNBT());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        engine.setStorage(tag.getDouble("Storage"));
        int condOrd = tag.getInt("SkyCondition");
        SkyCondition[] values = SkyCondition.values();
        if (condOrd >= 0 && condOrd < values.length) {
            engine.setSkyCondition(values[condOrd]);
        }
        engine.setTickCounter(tag.getInt("TickCounter"));
        if (tag.contains("ChargeSlots")) {
            chargeSlots.deserializeNBT(tag.getCompound("ChargeSlots"));
        }
    }

    @Override
    public Component getDisplayName() {
        if (solarTierSpec.legacyTier() != null) {
            return Component.translatable("container.ecera." + solarTierSpec.blockPath());
        }
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new SolarPanelMenu(containerId, playerInv, this, syncData);
    }

    // ---- EceraTelemetryProvider ----

    @Override
    public void writeEceraTelemetry(CompoundTag tag, @Nullable Direction hitSide) {
        tag.putLong("Eu", (long) Math.floor(engine.storage()));
        tag.putLong("EuMax", engine.maxStorage());
        tag.putInt("Gen", engine.currentGenerating());
    }

    @Override
    public void appendEceraClientTelemetry(
            CompoundTag tag, @Nullable Direction hitSide, Consumer<Component> out) {
        if (tag.contains("Gen")) {
            out.accept(Component.translatable("jade.ecera.generating", tag.getInt("Gen")));
        }
    }

    @Override
    public void appendEceraServerTelemetry(@Nullable Direction hitSide, Consumer<Component> out) {
        out.accept(Component.translatable("top.ecera.generating", engine.currentGenerating()));
    }
}
