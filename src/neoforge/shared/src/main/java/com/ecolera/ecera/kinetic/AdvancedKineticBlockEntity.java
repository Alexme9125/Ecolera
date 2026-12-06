package com.ecolera.ecera.kinetic;

import com.ecolera.ecera.api.EceraTelemetryFormat;
import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.api.EceraTelemetryReader;
import com.ecolera.ecera.bridge.EceraKineticSource;
import com.ecolera.ecera.bridge.EceraRotorHooks;
import com.ecolera.ecera.common.kinetic.EceraRotorDefinition;
import com.ecolera.ecera.common.kinetic.EceraRotorRegistry;
import com.ecolera.ecera.common.kinetic.KineticMachineTier;
import com.ecolera.ecera.common.kinetic.KineticTierSpec;
import com.ecolera.ecera.common.kinetic.RotorSpec;
import com.ecolera.ecera.common.kinetic.RotorWearAccumulator;
import com.ecolera.ecera.config.EceraConfig;
import com.ecolera.ecera.solar.EceraDataSync;
import com.ecolera.ecera.solar.EceraSaveBlockEntity;
import com.ecolera.ecera.solar.EceraTagIO;
import com.ecolera.ecera.solar.SolarKineticModule;
import com.ecolera.ecera.solar.SolarPlatform;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.access.MachineAccessTarget;
import com.machinera.mhera.equipment.WindMeter;
import com.machinera.mhera.power.WindMeterTarget;
import java.util.Locale;
import java.util.Objects;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Block entity backing all six Advanced Wind &amp; Water Kinetic Generators (Durable, Overclocked,
 * Precision).
 *
 * <p>Implements {@link EceraKineticSource} so Machinera's {@code mhera:kinetic_generator} draws scaled KU
 * natively, applies fractional rotor wear via {@link RotorWearAccumulator} &amp;
 * {@link EceraRotorHooks}, and syncs rotor type &amp; speed to the 3D spinning rotor BER.
 */
public class AdvancedKineticBlockEntity extends EceraSaveBlockEntity
        implements EceraKineticSource,
                WindMeterTarget,
                MachineAccessTarget,
                WorldlyContainer,
                MenuProvider,
                EceraTelemetryProvider {

    public static final int SLOT_ROTOR = 0;
    private static final int[] SLOTS_ROTOR = {SLOT_ROTOR};
    private static final int[] EMPTY_SLOTS = new int[0];
    private static final int WATER_RECHECK_INTERVAL = 40;

    private final KineticTierSpec kineticTierSpec;
    private final boolean waterType;
    private final RotorWearAccumulator wearAccumulator = new RotorWearAccumulator();
    private final NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);

    private AdvancedKineticPhysics.Status status = AdvancedKineticPhysics.Status.NO_ROTOR;
    private int currentKu;
    private int environmentReading;
    private boolean overWind;
    private boolean naturalWaterConnected;
    private long lastWaterCheckTick = Long.MIN_VALUE;
    private long lastDrawnTick = Long.MIN_VALUE;

    // Client-synced visual fields for the 3D rotor BER (string rotor definition ID; no ordinal coupling)
    private String visualRotorId = "";
    private int visualSpeedKu;

    public AdvancedKineticBlockEntity(BlockPos pos, BlockState state) {
        this(
                SolarKineticModule.KINETIC_GENERATOR_BE.get(),
                pos,
                state,
                state.getBlock() instanceof AdvancedKineticBlock block
                        ? block.getKineticTierSpec()
                        : KineticMachineTier.DURABLE,
                state.getBlock() instanceof AdvancedKineticBlock block && block.isWaterType());
    }

    public AdvancedKineticBlockEntity(
            BlockPos pos, BlockState state, KineticMachineTier kineticTier, boolean waterType) {
        this(
                SolarKineticModule.KINETIC_GENERATOR_BE.get(),
                pos,
                state,
                (KineticTierSpec) kineticTier,
                waterType);
    }

    public AdvancedKineticBlockEntity(
            BlockEntityType<?> type,
            BlockPos pos,
            BlockState state,
            KineticTierSpec kineticTierSpec,
            boolean waterType) {
        super(type, pos, state);
        this.kineticTierSpec =
                kineticTierSpec != null ? kineticTierSpec : KineticMachineTier.DURABLE;
        this.waterType = waterType;
    }

    /** Executes one server tick: evaluates wind/water KU, applies rotor wear, syncs visual state. */
    public void serverTick(ServerLevel level) {
        ItemStack rotorStack = items.get(SLOT_ROTOR);
        EceraRotorDefinition rotor = resolveInstalledRotorDefinition(rotorStack);
        Direction rotorFace = getRotorFace();

        if (waterType) {
            if (rotor == null || !rotor.waterAllowed()) {
                naturalWaterConnected = false;
                lastWaterCheckTick = Long.MIN_VALUE;
            } else if (lastWaterCheckTick == Long.MIN_VALUE
                    || level.getGameTime() - lastWaterCheckTick >= WATER_RECHECK_INTERVAL) {
                lastWaterCheckTick = level.getGameTime();
                naturalWaterConnected =
                        AdvancedKineticPhysics.checkNaturalWaterConnectivity(
                                level, worldPosition, rotorFace);
            }
        }

        AdvancedKineticPhysics.Sample sample =
                waterType
                        ? AdvancedKineticPhysics.sampleWater(
                                level, worldPosition, rotorFace, rotor, naturalWaterConnected)
                        : AdvancedKineticPhysics.sampleWind(level, worldPosition, rotorFace, rotor);

        status = sample.status();
        environmentReading = sample.environmentReading();
        overWind = sample.overWind();

        double scaledExact = sample.baseKu() * configuredOutputMultiplier();
        currentKu = scaledExact > 0.0 ? Math.max(1, (int) Math.round(scaledExact)) : 0;

        boolean spinning = rotor != null && currentKu > 0;
        if (spinning) {
            int wearDamage =
                    wearAccumulator.recordTick(true, overWind, configuredWearMultiplier());
            if (wearDamage > 0) {
                boolean broke = EceraRotorHooks.applyRotorDamage(this, SLOT_ROTOR, wearDamage);
                if (broke) {
                    currentKu = 0;
                    status = AdvancedKineticPhysics.Status.NO_ROTOR;
                    overWind = false;
                    rotor = null;
                    spinning = false;
                }
            }
        }

        // Update blockstate ACTIVE flag
        BlockState state = getBlockState();
        if (state.hasProperty(AdvancedKineticBlock.ACTIVE)
                && state.getValue(AdvancedKineticBlock.ACTIVE) != spinning) {
            level.setBlock(
                    worldPosition,
                    state.setValue(AdvancedKineticBlock.ACTIVE, spinning),
                    Block.UPDATE_ALL);
        }

        // Sync rotor definition ID & speed to clients when changed (supports arbitrary addon rotors)
        String nextRotorId = rotor == null ? "" : rotor.id();
        int nextVisualSpeed = spinning ? currentKu : 0;
        if (!Objects.equals(nextRotorId, visualRotorId)
                || Math.abs(nextVisualSpeed - visualSpeedKu) >= 4
                || (nextVisualSpeed == 0 && visualSpeedKu != 0)
                || (nextVisualSpeed > 0 && visualSpeedKu == 0)) {
            visualRotorId = nextRotorId;
            visualSpeedKu = nextVisualSpeed;
            BlockState current = getBlockState();
            level.sendBlockUpdated(worldPosition, current, current, Block.UPDATE_CLIENTS);
        }
    }

    /** Delivers KU to an adjacent {@code mhera:kinetic_generator} via {@link EceraKineticSource}. */
    @Override
    public int eceraDrawKinetic(ServerLevel level, Direction fromSide, int maxRequestedKu) {
        if (isRemoved() || maxRequestedKu <= 0 || currentKu <= 0) {
            return 0;
        }
        if (fromSide != getOutputFace()) {
            return 0;
        }
        long now = level.getGameTime();
        if (lastDrawnTick == now) {
            return 0;
        }
        lastDrawnTick = now;
        return Math.min(currentKu, maxRequestedKu);
    }

    @Override
    public boolean isKineticSource() {
        return true;
    }

    @Override
    public int currentKineticOutput() {
        return currentKu;
    }

    @Override
    public int maxKineticOutput() {
        return currentKu;
    }

    @Override
    public WindMeter.Reading readWindMeter(ServerLevel level) {
        if (waterType) {
            return null;
        }
        if (EceraRotorHooks.lookupDefinition(getItem(SLOT_ROTOR)) == null) {
            return new WindMeter.Reading(
                    Component.translatable("item.mhera.wind_meter.missing_rotor"), false);
        }
        return new WindMeter.Reading(
                Component.translatable(
                        "item.mhera.wind_meter.kinetic",
                        String.format(Locale.ROOT, "%.1f", (double) currentKu)),
                true);
    }

    public double configuredOutputMultiplier() {
        KineticMachineTier legacy = kineticTierSpec.legacyTier();
        if (legacy == KineticMachineTier.DURABLE) {
            return EceraConfig.durableKineticOutputMultiplier();
        }
        if (legacy == KineticMachineTier.OVERCLOCKED) {
            return EceraConfig.overclockedKineticOutputMultiplier();
        }
        if (legacy == KineticMachineTier.PRECISION) {
            return EceraConfig.precisionKineticOutputMultiplier();
        }
        return kineticTierSpec.outputMultiplier();
    }

    public double configuredWearMultiplier() {
        KineticMachineTier legacy = kineticTierSpec.legacyTier();
        if (legacy == KineticMachineTier.DURABLE) {
            return EceraConfig.durableKineticWearMultiplier();
        }
        if (legacy == KineticMachineTier.OVERCLOCKED) {
            return EceraConfig.overclockedKineticWearMultiplier();
        }
        if (legacy == KineticMachineTier.PRECISION) {
            return EceraConfig.precisionKineticWearMultiplier();
        }
        return kineticTierSpec.wearMultiplier();
    }

    public boolean acceptsRotor(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return waterType ? EceraRotorHooks.isWaterRotor(stack) : EceraRotorHooks.isRotor(stack);
    }

    /** Resolves the open {@link EceraRotorDefinition} for an installed rotor stack, or {@code null}. */
    public EceraRotorDefinition resolveInstalledRotorDefinition(ItemStack stack) {
        return EceraRotorHooks.lookupDefinition(stack);
    }

    public RotorSpec resolveInstalledRotor(ItemStack stack) {
        EceraRotorDefinition def = resolveInstalledRotorDefinition(stack);
        return def == null ? null : def.legacySpec();
    }

    public Direction getRotorFace() {
        BlockState state = getBlockState();
        if (state.getBlock() instanceof AdvancedKineticBlock block) {
            return block.getRotorFace(state);
        }
        return Direction.NORTH;
    }

    public Direction getOutputFace() {
        return getRotorFace().getOpposite();
    }

    // ---- Public getters for Menu, Renderer, Jade, and TOP ----

    public KineticTierSpec getKineticTierSpec() {
        return kineticTierSpec;
    }

    public KineticMachineTier getKineticTier() {
        KineticMachineTier legacy = kineticTierSpec.legacyTier();
        return legacy != null ? legacy : KineticMachineTier.DURABLE;
    }

    public boolean isWaterType() {
        return waterType;
    }

    public int getCurrentKu() {
        return currentKu;
    }

    public int getEnvironmentReading() {
        return environmentReading;
    }

    public AdvancedKineticPhysics.Status getStatus() {
        return status;
    }

    public boolean isOverWind() {
        return overWind;
    }

    public ItemStack getRotorStack() {
        return items.get(SLOT_ROTOR);
    }

    public int getRotorRemainingDurability() {
        ItemStack rotor = items.get(SLOT_ROTOR);
        int max = EceraRotorHooks.maxDurability(rotor);
        return max <= 0 ? 0 : Math.max(0, max - rotor.getDamageValue());
    }

    public int getRotorMaxDurability() {
        return EceraRotorHooks.maxDurability(items.get(SLOT_ROTOR));
    }

    public double getRotorRemainingPercent() {
        int max = getRotorMaxDurability();
        return max <= 0 ? 0.0 : (getRotorRemainingDurability() * 100.0) / max;
    }

    public double getRotorRemainingHours() {
        double wearMult = configuredWearMultiplier();
        if (wearMult <= 0.0) {
            return 0.0;
        }
        return (getRotorRemainingDurability() / wearMult) / 3600.0;
    }

    /** Returns client-synced open rotor definition for the 3D rotor BER, or {@code null} when empty. */
    public EceraRotorDefinition getVisualRotorDefinition() {
        if (visualRotorId == null || visualRotorId.isEmpty()) {
            return null;
        }
        return EceraRotorRegistry.DEFAULT.byId(visualRotorId).orElse(null);
    }

    /** Returns client-synced legacy {@link RotorSpec}, or {@code null} for empty or custom addon rotors. */
    public RotorSpec getVisualRotorSpec() {
        EceraRotorDefinition def = getVisualRotorDefinition();
        return def == null ? null : def.legacySpec();
    }

    /** Returns client-synced KU output driving rotor spin speed. */
    public int getVisualSpeedKu() {
        return visualSpeedKu;
    }

    // ---- Persistence & Client Sync ----

    @Override
    protected boolean hasClientSync() {
        return true;
    }

    @Override
    protected void writeSyncData(CompoundTag tag) {
        tag.putString("rotor_id", visualRotorId == null ? "" : visualRotorId);
        RotorSpec legacy = getVisualRotorSpec();
        tag.putInt("rotor_ord", legacy == null ? 0 : legacy.ordinal() + 1);
        tag.putInt("rotor_speed", visualSpeedKu);
    }

    @Override
    protected void readSyncData(EceraTagIO.Reader in) {
        String id = in.getString("rotor_id", "");
        if (!id.isEmpty()) {
            visualRotorId = id;
        } else {
            int legacyOrd = in.getInt("rotor_ord", 0);
            var values = RotorSpec.values();
            if (legacyOrd > 0 && legacyOrd <= values.length) {
                visualRotorId = EceraRotorRegistry.DEFAULT.forLegacySpec(values[legacyOrd - 1]).id();
            } else {
                visualRotorId = "";
            }
        }
        visualSpeedKu = in.getInt("rotor_speed", 0);
    }

    @Override
    protected void saveEcera(EceraTagIO.Writer out) {
        out.putItems("items", items);
        out.putInt("wear_ticks", wearAccumulator.activeTickCounter());
        out.putDouble("wear_frac", wearAccumulator.fractionalWear());
    }

    @Override
    protected void loadEcera(EceraTagIO.Reader in) {
        in.loadItems("items", items);
        wearAccumulator.restore(in.getInt("wear_ticks", 0), in.getDouble("wear_frac", 0.0));
        EceraRotorDefinition rotor = resolveInstalledRotorDefinition(items.get(SLOT_ROTOR));
        visualRotorId = rotor == null ? "" : rotor.id();
    }

    @Override
    protected Container dropInventory() {
        return this;
    }

    // ---- WorldlyContainer ----

    @Override
    public int[] getSlotsForFace(Direction side) {
        return MachineAccess.connects(this, side) ? SLOTS_ROTOR : EMPTY_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, Direction direction) {
        return MachineAccess.allowsInput(this, direction)
                && index == SLOT_ROTOR
                && acceptsRotor(stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return MachineAccess.allowsOutput(this, direction) && index == SLOT_ROTOR;
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        return items.get(SLOT_ROTOR).isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot == SLOT_ROTOR ? items.get(SLOT_ROTOR) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        var removed = ContainerHelper.removeItem(items, slot, amount);
        if (!removed.isEmpty()) {
            setChanged();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot != SLOT_ROTOR) {
            return;
        }
        items.set(SLOT_ROTOR, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        setChanged();
        if (level != null && !SolarPlatform.isClient(level)) {
            EceraRotorDefinition rotor = resolveInstalledRotorDefinition(stack);
            visualRotorId = rotor == null ? "" : rotor.id();
            if (rotor == null) {
                visualSpeedKu = 0;
            }
            BlockState st = getBlockState();
            level.sendBlockUpdated(worldPosition, st, st, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == SLOT_ROTOR && acceptsRotor(stack);
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        items.set(SLOT_ROTOR, ItemStack.EMPTY);
        setChanged();
    }

    // ---- MenuProvider ----

    @Override
    public Component getDisplayName() {
        KineticMachineTier legacy = kineticTierSpec.legacyTier();
        if (legacy != null) {
            String tierPrefix =
                    switch (legacy) {
                        case DURABLE -> "durable";
                        case OVERCLOCKED -> "overclocked";
                        case PRECISION -> "precision";
                        default -> "durable";
                    };
            String kind = waterType ? "water" : "wind";
            return Component.translatable(
                    "container.ecera." + tierPrefix + "_" + kind + "_kinetic_generator");
        }
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new AdvancedKineticMenu(containerId, playerInv, this);
    }

    // ---- EceraTelemetryProvider ----

    @Override
    public void writeEceraTelemetry(CompoundTag tag, Direction hitSide) {
        String tierKey =
                kineticTierSpec.legacyTier() == KineticMachineTier.STANDARD
                        ? "STANDARD"
                        : kineticTierSpec.tooltipKey();
        tag.putString("KinTierKey", tierKey == null ? kineticTierSpec.id() : tierKey);
        tag.putInt("Ku", getCurrentKu());
        tag.putInt("Status", getStatus().ordinal());
        tag.putBoolean("OverWind", isOverWind());
        ItemStack rotor = getRotorStack();
        int max = getRotorMaxDurability();
        if (!rotor.isEmpty() && max > 0) {
            tag.putBoolean("HasRotor", true);
            tag.putString("RotorKey", rotor.getItem().getDescriptionId());
            tag.putDouble("RotorPct", getRotorRemainingPercent());
            tag.putDouble("RotorHrs", getRotorRemainingHours());
        } else {
            tag.putBoolean("HasRotor", false);
        }
    }

    @Override
    public void appendEceraClientTelemetry(
            EceraTelemetryReader tag, Direction hitSide, Consumer<Component> out) {
        var statuses = AdvancedKineticPhysics.Status.values();
        int stOrd = tag.getInt("Status", 0);
        var st =
                stOrd >= 0 && stOrd < statuses.length
                        ? statuses[stOrd]
                        : AdvancedKineticPhysics.Status.NO_ROTOR;
        emitTelemetry(
                out,
                true,
                EceraTelemetryFormat.kineticTierComponentByKey(tag.getString("KinTierKey", "")),
                tag.getInt("Ku", 0),
                st,
                tag.getBoolean("OverWind", false),
                tag.getBoolean("HasRotor", false),
                tag.getString("RotorKey", ""),
                tag.getDouble("RotorPct", 0.0),
                tag.getDouble("RotorHrs", 0.0));
    }

    @Override
    public boolean hasDirectServerTelemetry() {
        return true;
    }

    @Override
    public void appendEceraServerTelemetry(Direction hitSide, Consumer<Component> out) {
        ItemStack rotor = getRotorStack();
        boolean hasRotor = !rotor.isEmpty() && getRotorMaxDurability() > 0;
        emitTelemetry(
                out,
                false,
                EceraTelemetryFormat.kineticTierComponent(kineticTierSpec),
                getCurrentKu(),
                getStatus(),
                isOverWind(),
                hasRotor,
                hasRotor ? rotor.getItem().getDescriptionId() : "",
                getRotorRemainingPercent(),
                getRotorRemainingHours());
    }

    private static void emitTelemetry(
            Consumer<Component> out,
            boolean jade,
            net.minecraft.network.chat.MutableComponent tierComponent,
            int ku,
            AdvancedKineticPhysics.Status status,
            boolean overWind,
            boolean hasRotor,
            String rotorDescId,
            double rotorPct,
            double rotorHours) {
        out.accept(tierComponent.withStyle(ChatFormatting.AQUA));
        if (hasRotor) {
            if (rotorDescId != null && !rotorDescId.isEmpty()) {
                out.accept(
                        Component.translatable(rotorDescId)
                                .append(Component.literal(" · "))
                                .append(
                                        Component.translatable(
                                                jade
                                                        ? "jade.ecera.rotor_life"
                                                        : "top.ecera.rotor_life",
                                                String.format(Locale.ROOT, "%.1f", rotorPct),
                                                String.format(Locale.ROOT, "%.1f", rotorHours))));
            } else {
                out.accept(
                        Component.translatable(
                                jade ? "jade.ecera.rotor_life" : "top.ecera.rotor_life",
                                String.format(Locale.ROOT, "%.1f", rotorPct),
                                String.format(Locale.ROOT, "%.1f", rotorHours)));
            }
        } else {
            out.accept(
                    Component.translatable("gui.ecera.kinetic.no_rotor")
                            .withStyle(ChatFormatting.GRAY));
        }
        if (overWind || status == AdvancedKineticPhysics.Status.OVERWIND) {
            out.accept(
                    Component.translatable("gui.ecera.kinetic.overwind")
                            .withStyle(ChatFormatting.RED));
        } else if (status == AdvancedKineticPhysics.Status.OBSTRUCTED) {
            out.accept(
                    Component.translatable("gui.ecera.kinetic.obstructed")
                            .withStyle(ChatFormatting.GOLD));
        } else if (status == AdvancedKineticPhysics.Status.NO_WATER) {
            out.accept(
                    Component.translatable("gui.ecera.kinetic.no_water")
                            .withStyle(ChatFormatting.GOLD));
        }
    }
}
