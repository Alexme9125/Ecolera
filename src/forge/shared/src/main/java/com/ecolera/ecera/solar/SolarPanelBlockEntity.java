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
import com.ecolera.ecera.rules.WorldRules;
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

    /** Appended after the existing slots so pre-upgrade inventories retain their ordering. */
    public static final int SLOT_IO = 4;

    static boolean isIoUpgrade(ItemStack stack) {
        return !stack.isEmpty() && com.machinera.mhera.content.UpgradeIds.TRANSFORMER
                .equals(com.ecolera.ecera.bridge.EceraBridgePlatform.itemId(stack));
    }

    public static final int CHARGE_SLOT_COUNT = 4;
    public static final int INVENTORY_SIZE = 5;

    private final SolarTierSpec solarTierSpec;
    private final SolarPanelEngine engine;
    private long lastTick = Long.MIN_VALUE;

    private final ItemStackHandler chargeSlots =
            new ItemStackHandler(INVENTORY_SIZE) {
                @Override
                public int getSlotLimit(int slot) {
                    return slot == SLOT_IO ? 4 : 1;
                }

                @Override
                public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                    return slot == SLOT_IO ? isIoUpgrade(stack) : EceraEnergyHelper.acceptsCharge(stack, engine.tier(), true);
                }

                @Override
                protected void onContentsChanged(int slot) {
                    setChanged();
                }
            };

    private LazyOptional<IItemHandler> itemHandlerCap = LazyOptional.of(() -> new net.minecraftforge.items.wrapper.RangedWrapper(chargeSlots, 0, CHARGE_SLOT_COUNT));

    private final ContainerData syncData =
            new ContainerData() {
                @Override
                public int get(int index) {
                    long stored = (long) engine.storage();
                    long max = engine.maxStorage();
                    return switch (index) {
                        case 0, 1, 2, 3 -> (int) (stored >>> (16 * index)) & 0xffff;
                        case 4, 5, 6, 7 -> (int) (max >>> (16 * (index - 4))) & 0xffff;
                        case 8 -> engine.currentGenerating() & 0xffff;
                        case 9 -> (engine.currentGenerating() >>> 16) & 0xffff;
                        case 10 -> engine.tier();
                        case 11 -> engine.skyCondition().ordinal();
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {}

                @Override
                public int getCount() {
                    return 12;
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

    public static long configuredStorage(SolarTierSpec spec) {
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
        SimpleContainer drops = new SimpleContainer(INVENTORY_SIZE);
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            drops.setItem(i, chargeSlots.getStackInSlot(i));
        }
        return drops;
    }

    public void serverTick() {
        if (WorldRules.blocked(getBlockState())) return;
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

        double before = engine.storage();
        var io = chargeSlots.getStackInSlot(SLOT_IO);
        engine.setIoUpgrades(isIoUpgrade(io) ? io.getCount() : 0);
        engine.tick(hasSky, seesSky, isDay, isRaining, canRain);
        long charged = 0;
        for (int i = 0; i < CHARGE_SLOT_COUNT; i++) {
            ItemStack stack = chargeSlots.getStackInSlot(i);
            if (!stack.isEmpty()) {
                charged += com.machinera.mhera.power.FeTransfer.charge(this, stack, maxExtract());
            }
        }
        if (charged > 0.0 || engine.storage() != before) {
            setChanged();
        }
    }

    // ---- WorldEnergy / WorldPowerPort / EuBuffer ----

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel && !WorldRules.blocked(getBlockState())) {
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
        energyCache.invalidate();
        itemHandlerCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemHandlerCap = LazyOptional.of(() -> new net.minecraftforge.items.wrapper.RangedWrapper(chargeSlots, 0, CHARGE_SLOT_COUNT));
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(
            @NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) return energyCache.energy(side).cast();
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
        return !WorldRules.blocked(getBlockState());
    }

    @Override
    public double offer() {
        return WorldRules.blocked(getBlockState()) ? 0 : engine.offeredEnergy();
    }


    @Override
    public double draw(double amount) {
        if (WorldRules.blocked(getBlockState())) return 0;
        double drawn = engine.drawEnergy(amount);
        if (drawn > 0.0) {
            setChanged();
        }
        return drawn;
    }


    @Override
    public EuBuffer.Reading bufferedEu() {
        return new EuBuffer.Reading(engine.storage(), engine.maxStorage());
    }

    // ---- NBT & MenuProvider ----

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("fe", (long) engine.storage());
        tag.putInt("SkyCondition", engine.skyCondition().ordinal());
        tag.putInt("TickCounter", engine.tickCounter());
        tag.put("ChargeSlots", chargeSlots.serializeNBT());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        engine.setStorage(tag.getLong("fe"));
        int condOrd = tag.getInt("SkyCondition");
        SkyCondition[] values = SkyCondition.values();
        if (condOrd >= 0 && condOrd < values.length) {
            engine.setSkyCondition(values[condOrd]);
        }
        engine.setTickCounter(tag.getInt("TickCounter"));
        if (tag.contains("ChargeSlots")) {
            CompoundTag saved = tag.getCompound("ChargeSlots").copy();
            saved.putInt("Size", INVENTORY_SIZE);
            chargeSlots.deserializeNBT(saved);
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
        tag.putLong("Fe", (long) Math.floor(engine.storage()));
        tag.putLong("FeMax", engine.maxStorage());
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

    private final com.machinera.mhera.access.MachinePortCache energyCache =
            new com.machinera.mhera.access.MachinePortCache(this);

    @Override
    public long maxReceive() { return 0; }

    @Override
    public long maxExtract() { return WorldRules.blocked(getBlockState()) ? 0 : (long) engine.outputLimit(); }
}
