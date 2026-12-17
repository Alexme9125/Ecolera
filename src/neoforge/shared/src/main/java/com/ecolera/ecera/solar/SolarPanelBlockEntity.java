package com.ecolera.ecera.solar;

import com.ecolera.ecera.api.EceraSolarHelmet;
import com.ecolera.ecera.api.EceraTelemetryFormat;
import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.api.EceraTelemetryReader;
import com.ecolera.ecera.common.solar.SkyCondition;
import com.ecolera.ecera.common.solar.SolarPanelEngine;
import com.ecolera.ecera.common.solar.SolarTier;
import com.ecolera.ecera.common.solar.SolarTierSpec;
import com.ecolera.ecera.config.EceraConfig;
import com.ecolera.ecera.rules.WorldRules;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.access.MachineAccessTarget;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.power.FeItems;
import com.machinera.mhera.platform.CapabilityFacade.Face;
import com.machinera.mhera.power.EuBuffer;
import com.machinera.mhera.power.WorldEnergy;
import com.machinera.mhera.power.WorldPowerPort;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Block entity backing the four high-tier solar panel generators.
 *
 * <p>Charges up to four electric items BEFORE offering remaining FE to the Machinera energy network.
 * Explicitly relaxes the charger tier check for Ecolera's own {@link SolarHelmetItem}s while
 * preserving standard IC2 voltage tier validation for all other electric items.
 */
public class SolarPanelBlockEntity extends EceraSaveBlockEntity
        implements WorldPowerPort,
                EuBuffer,
                MachineAccessTarget,
                WorldlyContainer,
                MenuProvider,
                EceraTelemetryProvider {

    /** Number of item charging slots in every solar panel. */
    /** Appended after the existing slots so pre-upgrade inventories retain their ordering. */
    public static final int SLOT_IO = 4;

    static boolean isIoUpgrade(ItemStack stack) {
        return !stack.isEmpty() && com.machinera.mhera.content.UpgradeIds.TRANSFORMER
                .equals(com.ecolera.ecera.giant.GiantGasPlatform.itemId(stack));
    }

    public static final int CHARGE_SLOTS = 4;
    public static final int INVENTORY_SIZE = 5;

    private static final int[] ALL_SLOTS = {0, 1, 2, 3};
    private static final int[] EMPTY_SLOTS = new int[0];
    private static final Set<Face> ALL_FACES = Set.of(Face.values());
    private static final EnergyGraph.Ports SOURCE_PORTS =
            new EnergyGraph.Ports(Set.of(), ALL_FACES, false);

    private final SolarTierSpec solarTierSpec;
    private final SolarPanelEngine engine;
    private final NonNullList<ItemStack> items =
            NonNullList.withSize(INVENTORY_SIZE, ItemStack.EMPTY);
    private long lastTickedGameTime = Long.MIN_VALUE;

    /** Constructs a solar panel block entity inferring its tier from {@code state}. */
    public SolarPanelBlockEntity(BlockPos pos, BlockState state) {
        this(
                SolarKineticModule.SOLAR_PANEL_BE.get(),
                pos,
                state,
                state.getBlock() instanceof SolarPanelBlock block
                        ? block.getSolarTierSpec()
                        : SolarTier.ADVANCED);
    }

    /** Constructs a solar panel block entity for the specified built-in {@link SolarTier}. */
    public SolarPanelBlockEntity(BlockPos pos, BlockState state, SolarTier solarTier) {
        this(SolarKineticModule.SOLAR_PANEL_BE.get(), pos, state, (SolarTierSpec) solarTier);
    }

    /** Constructs a solar panel block entity for any open {@link SolarTierSpec} and BE type. */
    public SolarPanelBlockEntity(
            BlockEntityType<?> type,
            BlockPos pos,
            BlockState state,
            SolarTierSpec solarTierSpec) {
        super(type, pos, state);
        this.solarTierSpec = solarTierSpec != null ? solarTierSpec : SolarTier.ADVANCED;
        this.engine = createConfiguredEngine(this.solarTierSpec);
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

    private static SolarPanelEngine createConfiguredEngine(SolarTierSpec spec) {
        return new SolarPanelEngine(
                configuredDayPower(spec),
                configuredNightPower(spec),
                configuredStorage(spec),
                configuredTier(spec));
    }

    /** Runs one server tick: sky evaluation, FE generation, and slot charging before grid draw. */
    public void serverTick(ServerLevel level) {
        if (WorldRules.blocked(getBlockState())) return;
        lastTickedGameTime = level.getGameTime();
        double beforeStorage = engine.storage();
        SkyCondition beforeSky = engine.skyCondition();

        boolean hasSky = level.dimensionType().hasSkyLight();
        boolean seesSky = level.canSeeSky(worldPosition.above());
        boolean isDay = SolarPlatform.isDay(level);
        boolean isRaining = level.isRaining() || level.isThundering();
        boolean canRain = level.getBiome(worldPosition).value().hasPrecipitation();

        var io = items.get(SLOT_IO);
        engine.setIoUpgrades(isIoUpgrade(io) ? io.getCount() : 0);
        engine.tick(hasSky, seesSky, isDay, isRaining, canRain);
        long charged = 0;
        for (int slot = 0; slot < CHARGE_SLOTS; slot++) {
            ItemStack stack = items.get(slot);
            if (!stack.isEmpty()) {
                charged += com.machinera.mhera.power.FeTransfer.charge(this, stack, maxExtract());
            }
        }

        if (charged > 0.0
                || engine.storage() != beforeStorage
                || engine.skyCondition() != beforeSky) {
            setChanged();
        }
    }


    /**
     * Returns {@code true} if {@code stack} may be placed into a charging slot of this panel.
     * Solar helmets with tier relaxation bypass the panel's voltage tier check.
     */
    public boolean acceptsChargeItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof EceraSolarHelmet helmet
                && helmet.relaxesSolarPanelChargeTier()) {
            return true;
        }
        return FeItems.canCharge(stack);
    }

    /** Returns {@code true} if the electric item in a charge slot has reached full charge. */
    public boolean isChargeComplete(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof EceraSolarHelmet helmet) {
            return helmet.eceraStored(stack) >= helmet.eceraCapacity(stack);
        }
        return FeItems.full(stack);
    }

    // ---- Public getters for Menus, Jade, and TOP ----

    public SolarTierSpec getSolarTierSpec() {
        return solarTierSpec;
    }

    public SolarTier getSolarTier() {
        SolarTier legacy = solarTierSpec.legacyTier();
        return legacy != null ? legacy : SolarTier.ADVANCED;
    }

    public SolarPanelEngine getEngine() {
        return engine;
    }

    public double getStoredEu() {
        return engine.storage();
    }

    public long getMaxStorage() {
        return engine.maxStorage();
    }

    public int getCurrentGenerating() {
        return engine.currentGenerating();
    }

    public SkyCondition getSkyCondition() {
        return engine.skyCondition();
    }

    public int getOutputTier() {
        return engine.tier();
    }

    public double getMaxOutput() {
        return engine.outputLimit();
    }

    // ---- WorldPowerPort / EuBuffer / EnergyNetwork lifecycle ----

    @Override
    public void onLoad() {
        super.onLoad();
        if (!WorldRules.blocked(getBlockState())) WorldEnergy.connect(this);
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
    public boolean ranThisTick(ServerLevel level) {
        return lastTickedGameTime == level.getGameTime();
    }

    @Override
    public EnergyGraph.Ports energyPorts() {
        return SOURCE_PORTS;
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

    // ---- Persistence ----

    @Override
    protected void saveEcera(EceraTagIO.Writer out) {
        out.putItems("items", items);
        out.putLong("fe", (long) engine.storage());
        out.putInt("sky", engine.skyCondition().ordinal());
        out.putInt("sky_tick", engine.tickCounter());
    }

    @Override
    protected void loadEcera(EceraTagIO.Reader in) {
        in.loadItems("items", items);
        engine.setStorage(in.getLong("fe", 0L));
        int skyOrd = in.getInt("sky", SkyCondition.NONE.ordinal());
        var values = SkyCondition.values();
        engine.setSkyCondition(
                skyOrd >= 0 && skyOrd < values.length ? values[skyOrd] : SkyCondition.NONE);
        engine.setTickCounter(in.getInt("sky_tick", 0));
    }

    @Override
    protected Container dropInventory() {
        return this;
    }

    // ---- WorldlyContainer (4 charging slots) ----

    @Override
    public int[] getSlotsForFace(Direction side) {
        return MachineAccess.connects(this, side) ? ALL_SLOTS : EMPTY_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, Direction direction) {
        return index >= 0 && index < CHARGE_SLOTS && MachineAccess.allowsInput(this, direction) && canPlaceItem(index, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return index >= 0 && index < CHARGE_SLOTS && MachineAccess.allowsOutput(this, direction) && isChargeComplete(stack);
    }

    @Override
    public int getContainerSize() {
        return INVENTORY_SIZE;
    }

    @Override
    public boolean isEmpty() {
        for (var stack : items) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot >= 0 && slot < INVENTORY_SIZE ? items.get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        var result = ContainerHelper.removeItem(items, slot, amount);
        if (!result.isEmpty()) {
            setChanged();
        }
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= INVENTORY_SIZE) {
            return;
        }
        items.set(slot, stack);
        if (slot != SLOT_IO && stack.getCount() > 1) stack.setCount(1);
        setChanged();
    }

    @Override
    public int getMaxStackSize() {
        return 4;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == SLOT_IO ? isIoUpgrade(stack) : slot >= 0 && slot < CHARGE_SLOTS && acceptsChargeItem(stack);
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            items.set(i, ItemStack.EMPTY);
        }
        setChanged();
    }

    // ---- MenuProvider ----

    @Override
    public Component getDisplayName() {
        if (solarTierSpec.legacyTier() != null) {
            return Component.translatable("container.ecera." + solarTierSpec.blockPath());
        }
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new SolarPanelMenu(containerId, playerInv, this);
    }

    // ---- EceraTelemetryProvider ----

    @Override
    public void writeEceraTelemetry(CompoundTag tag, Direction hitSide) {
        tag.putLong("Fe", Math.round(getStoredEu()));
        tag.putLong("FeMax", getMaxStorage());
        tag.putInt("Sky", getSkyCondition().ordinal());
        tag.putInt("Gen", getCurrentGenerating());
        tag.putLong("MaxOut", Math.round(getMaxOutput()));
        tag.putInt("Tier", getOutputTier());
    }

    @Override
    public void appendEceraClientTelemetry(
            EceraTelemetryReader tag, Direction hitSide, Consumer<Component> out) {
        emitTelemetry(
                out,
                true,
                tag.getLong("Fe", 0L),
                tag.getLong("FeMax", 0L),
                EceraTelemetryFormat.skyByOrdinal(tag.getInt("Sky", 0)),
                tag.getInt("Gen", 0),
                tag.getLong("MaxOut", 0L),
                tag.getInt("Tier", 1));
    }

    @Override
    public boolean hasDirectServerTelemetry() {
        return true;
    }

    @Override
    public void appendEceraServerTelemetry(Direction hitSide, Consumer<Component> out) {
        emitTelemetry(
                out,
                false,
                Math.round(getStoredEu()),
                getMaxStorage(),
                getSkyCondition(),
                getCurrentGenerating(),
                Math.round(getMaxOutput()),
                getOutputTier());
    }

    private static void emitTelemetry(
            Consumer<Component> out,
            boolean jade,
            long fe,
            long feMax,
            SkyCondition sky,
            int generating,
            long maxOut,
            int tier) {
        out.accept(EceraTelemetryFormat.skyComponent(sky));
        out.accept(
                Component.translatable(
                        jade ? "jade.ecera.generating" : "top.ecera.generating",
                        EceraDataSync.formatInt(generating)));
        out.accept(
                Component.translatable(
                                "gui.ecera.solar.max_output", EceraDataSync.formatInt(maxOut), tier)
                        .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public long maxReceive() { return 0; }

    @Override
    public long maxExtract() { return WorldRules.blocked(getBlockState()) ? 0 : (long) engine.outputLimit(); }
}
