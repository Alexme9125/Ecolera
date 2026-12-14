package com.ecolera.ecera.solar;

import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.api.EceraTelemetryReader;
import com.ecolera.ecera.common.solar.MolecularTransformerEngine;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.access.MachineAccessTarget;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.platform.CapabilityFacade.Face;
import com.machinera.mhera.power.EuBuffer;
import com.machinera.mhera.power.WorldEnergy;
import com.machinera.mhera.power.WorldPowerPort;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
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
 * Block entity for {@code ecc2:molecular_transformer}, backed by {@link MolecularTransformerEngine}
 * (Tier 14 unlimited sink, exact {@link #receive(double)}, zero item loss on full output, capped
 * idle grace ticks, light level 12 while active).
 */
public class MolecularTransformerBlockEntity extends EceraSaveBlockEntity
        implements WorldPowerPort,
                EuBuffer,
                MachineAccessTarget,
                WorldlyContainer,
                MenuProvider,
                EceraTelemetryProvider {

    public static final int SLOT_INPUT = 0;
    public static final int SLOT_OUTPUT = 1;
    public static final int SLOT_COUNT = 2;

    private static final int[] SLOTS_INPUT = {SLOT_INPUT};
    private static final int[] SLOTS_OUTPUT = {SLOT_OUTPUT};
    private static final int[] SLOTS_ALL = {SLOT_INPUT, SLOT_OUTPUT};
    private static final int[] EMPTY_SLOTS = new int[0];
    private static final Set<Face> ALL_FACES = Set.of(Face.values());
    private static final EnergyGraph.Ports SINK_PORTS =
            new EnergyGraph.Ports(ALL_FACES, Set.of(), false);

    private final MolecularTransformerEngine engine = new MolecularTransformerEngine();
    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private ItemStack pendingOutput = ItemStack.EMPTY;
    private long lastTickedGameTime = Long.MIN_VALUE;
    private boolean clientActive;

    public MolecularTransformerBlockEntity(BlockPos pos, BlockState state) {
        this(SolarKineticModule.MOLECULAR_TRANSFORMER_BE.get(), pos, state);
    }

    public MolecularTransformerBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** Executes one server tick against live {@code ecc2:molecular_transformer} recipes. */
    public void serverTick(ServerLevel level) {
        lastTickedGameTime = level.getGameTime();
        boolean wasActive = engine.isActive();
        long prevUsed = engine.energyUsed();

        ItemStack input = items.get(SLOT_INPUT);
        var match =
                input.isEmpty()
                        ? null
                        : SolarPlatform.findMolecularTransformerRecipe(level, input);

        String recipeKey = null;
        long recipeEnergy = 0;
        ItemStack resolvedOut = ItemStack.EMPTY;
        boolean canAcceptOut = false;

        if (match != null) {
            resolvedOut = match.recipe().resolveOutput();
            if (!resolvedOut.isEmpty() && match.recipe().energy() > 0L) {
                recipeKey = match.id();
                recipeEnergy = match.recipe().energy();
                canAcceptOut = canAcceptOutput(resolvedOut);
            }
        }
        pendingOutput = resolvedOut;

        var result = engine.tick(recipeKey, recipeEnergy, canAcceptOut);
        if (result == MolecularTransformerEngine.TickResult.COMPLETED
                && match != null
                && !resolvedOut.isEmpty()) {
            input.shrink(match.recipe().inputCount());
            if (input.isEmpty()) {
                items.set(SLOT_INPUT, ItemStack.EMPTY);
            }
            insertOutput(resolvedOut);
            setChanged();
        } else if (engine.energyUsed() != prevUsed) {
            setChanged();
        }

        boolean nowActive = engine.isActive();
        BlockState state = getBlockState();
        if (state.hasProperty(MolecularTransformerBlock.ACTIVE)
                && state.getValue(MolecularTransformerBlock.ACTIVE) != nowActive) {
            level.setBlock(
                    worldPosition,
                    state.setValue(MolecularTransformerBlock.ACTIVE, nowActive),
                    Block.UPDATE_ALL);
            level.sendBlockUpdated(worldPosition, state, getBlockState(), Block.UPDATE_CLIENTS);
        } else if (wasActive != nowActive) {
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    private boolean canAcceptOutput(ItemStack result) {
        if (result.isEmpty()) {
            return false;
        }
        ItemStack current = items.get(SLOT_OUTPUT);
        if (current.isEmpty()) {
            return result.getCount() <= Math.min(getMaxStackSize(), result.getMaxStackSize());
        }
        if (!ItemStack.isSameItemSameComponents(current, result)) {
            return false;
        }
        int maxStack = Math.min(getMaxStackSize(), current.getMaxStackSize());
        return current.getCount() + result.getCount() <= maxStack;
    }

    private void insertOutput(ItemStack result) {
        ItemStack current = items.get(SLOT_OUTPUT);
        if (current.isEmpty()) {
            items.set(SLOT_OUTPUT, result.copy());
        } else {
            current.grow(result.getCount());
        }
    }

    // ---- Public getters for Menu, Renderer, Jade, and TOP ----

    public MolecularTransformerEngine getEngine() {
        return engine;
    }

    public boolean isWorking() {
        return engine.isWorking();
    }

    public boolean isActive() {
        if (level != null && SolarPlatform.isClient(level)) {
            BlockState state = getBlockState();
            return clientActive
                    || (state.hasProperty(MolecularTransformerBlock.ACTIVE)
                            && state.getValue(MolecularTransformerBlock.ACTIVE));
        }
        return engine.isActive();
    }

    public boolean isOutputBlocked() {
        return engine.isOutputBlocked();
    }

    int energyWord(int index) { return engine.energyWord(index); }

    public long getEnergyUsed() {
        return engine.energyUsed();
    }

    public long getTotalFe() {
        return engine.totalFe();
    }

    public long getLastTickPower() {
        return engine.lastTickPower();
    }

    public double getProgress() {
        return engine.progress();
    }

    public int getProgressPercent() {
        return engine.progressPercent();
    }

    public ItemStack getInputStack() {
        return items.get(SLOT_INPUT);
    }

    public ItemStack getOutputStack() {
        return items.get(SLOT_OUTPUT);
    }

    public ItemStack getPendingOutput() {
        return pendingOutput;
    }

    public int getPendingOutputItemId() {
        return pendingOutput.isEmpty() ? -1 : BuiltInRegistries.ITEM.getId(pendingOutput.getItem());
    }

    public int getPendingOutputCount() {
        return pendingOutput.isEmpty() ? 0 : pendingOutput.getCount();
    }

    // ---- WorldPowerPort & EuBuffer ----

    @Override
    public void onLoad() {
        super.onLoad();
        WorldEnergy.connect(this);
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
        return SINK_PORTS;
    }

    @Override
    public boolean source() {
        return false;
    }


    @Override
    public double receive(double amount) {
        if (amount <= 0.0 || !Double.isFinite(amount)) {
            return 0.0;
        }
        return receiveFe((long) amount, false);
    }

    @Override
    public EuBuffer.Reading bufferedEu() {
        if (engine.totalFe() <= 0.0) {
            return new EuBuffer.Reading(0.0, 0.0);
        }
        return new EuBuffer.Reading(engine.energyUsed() + engine.energyIn(), engine.totalFe());
    }

    // ---- Persistence & Client Sync ----

    @Override
    protected boolean hasClientSync() {
        return true;
    }

    @Override
    protected void writeSyncData(CompoundTag tag) {
        tag.putBoolean("active", engine.isActive());
    }

    @Override
    protected void readSyncData(EceraTagIO.Reader in) {
        this.clientActive = in.getBoolean("active", false);
    }

    @Override
    protected void saveEcera(EceraTagIO.Writer out) {
        out.putItems("items", items);
        out.putBoolean("working", engine.isWorking());
        out.putString(
                "recipe_key",
                engine.activeRecipeKey() == null ? "" : engine.activeRecipeKey());
        out.putBoolean("output_blocked", engine.isOutputBlocked());
        out.putLong("total_fe", engine.totalFe());
        out.putLong("energy_used_fe", engine.energyUsed());
        out.putLong("energy_in_fe", engine.energyIn());
        out.putInt("idle_ticks", engine.idleTicks());
    }

    @Override
    protected void loadEcera(EceraTagIO.Reader in) {
        in.loadItems("items", items);
        boolean working = in.getBoolean("working", false);
        String key = in.getString("recipe_key", "");
        long total = in.getLong("total_fe", 0L);
        long used = in.getLong("energy_used_fe", 0L);
        long buffered = in.getLong("energy_in_fe", 0L);
        int idle = in.getInt("idle_ticks", MolecularTransformerEngine.MAX_IDLE_TICKS);
        engine.restoreState(working, key.isEmpty() ? null : key, total, used, buffered, idle, in.getBoolean("output_blocked", false));
        this.clientActive = engine.isActive();
    }

    @Override
    protected Container dropInventory() {
        return this;
    }

    // ---- WorldlyContainer ----

    @Override
    public int[] getSlotsForFace(Direction side) {
        if (!MachineAccess.connects(this, side)) {
            return EMPTY_SLOTS;
        }
        if (side == Direction.DOWN) {
            return SLOTS_OUTPUT;
        }
        if (side == Direction.UP) {
            return SLOTS_INPUT;
        }
        return SLOTS_ALL;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, Direction direction) {
        return MachineAccess.allowsInput(this, direction)
                && index == SLOT_INPUT
                && !stack.isEmpty();
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return MachineAccess.allowsOutput(this, direction) && index == SLOT_OUTPUT;
    }

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    public boolean isEmpty() {
        return items.get(SLOT_INPUT).isEmpty() && items.get(SLOT_OUTPUT).isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot >= 0 && slot < SLOT_COUNT ? items.get(slot) : ItemStack.EMPTY;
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
        if (slot < 0 || slot >= SLOT_COUNT) {
            return;
        }
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == SLOT_INPUT;
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        items.set(SLOT_INPUT, ItemStack.EMPTY);
        items.set(SLOT_OUTPUT, ItemStack.EMPTY);
        setChanged();
    }

    // ---- MenuProvider ----

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.ecera.molecular_transformer");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new MolecularTransformerMenu(containerId, playerInv, this);
    }

    // ---- EceraTelemetryProvider ----

    @Override
    public void writeEceraTelemetry(CompoundTag tag, Direction hitSide) {
        tag.putBoolean("Working", isWorking());
        tag.putBoolean("Blocked", isOutputBlocked());
        tag.putInt("Prog", getProgressPercent());
        tag.putLong("FeUsed", getEnergyUsed());
        tag.putLong("FeTotal", getTotalFe());
        tag.putLong("FeIn", getLastTickPower());
        tag.putLong("FeBuffered", engine.energyIn());
    }

    @Override
    public void appendEceraClientTelemetry(
            EceraTelemetryReader tag, Direction hitSide, Consumer<Component> out) {
        emitTelemetry(
                out,
                true,
                tag.getBoolean("Working", false),
                tag.getBoolean("Blocked", false),
                tag.getInt("Prog", 0),
                tag.getLong("FeUsed", 0L),
                tag.getLong("FeTotal", 0L),
                tag.getLong("FeIn", 0L), tag.getLong("FeBuffered", 0L));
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
                isWorking(),
                isOutputBlocked(),
                getProgressPercent(),
                getEnergyUsed(),
                getTotalFe(),
                getLastTickPower(), engine.energyIn());
    }

    private static void emitTelemetry(
            Consumer<Component> out,
            boolean jade,
            boolean working,
            boolean blocked,
            int progressPct,
            long feUsed,
            long feTotal,
            long feIn, long buffered) {
        if (working || blocked || feTotal > 0L) {
            out.accept(
                    Component.translatable(
                            jade ? "jade.ecera.progress" : "top.ecera.progress", progressPct));
            out.accept(
                    Component.translatable(
                                    "gui.ecera.mt.input_fe", EceraDataSync.formatInt(feIn))
                            .withStyle(ChatFormatting.GREEN));
            out.accept(Component.translatable(jade ? "jade.ecera.fe" : "top.ecera.fe", feUsed, feTotal));
            out.accept(Component.translatable("gui.ecera.mt.buffered", buffered));
            if (blocked) {
                out.accept(
                        Component.translatable("gui.ecera.mt.output_full")
                                .withStyle(ChatFormatting.GOLD));
            }
        } else {
            out.accept(Component.translatable("gui.ecera.mt.idle").withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public long feStored() { return engine.energyUsed() + engine.energyIn(); }

    @Override
    public long feCapacity() { return engine.totalFe(); }

    @Override
    public long maxReceive() { return Long.MAX_VALUE; }

    @Override
    public long maxExtract() { return 0; }

    @Override
    public long receiveFe(long amount, boolean simulate) {
        long accepted = engine.receive(amount, simulate);
        if (!simulate && accepted > 0) setChanged();
        return accepted;
    }
}
