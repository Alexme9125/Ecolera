package com.ecolera.ecera.solar;

import com.ecolera.ecera.Ecolera;
import com.ecolera.ecera.api.EceraSolarHelmet;
import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.bridge.EceraEnergyHelper;
import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.solar.SolarHelmetDefinition;
import com.ecolera.ecera.common.solar.SolarHelmetEngine;
import com.ecolera.ecera.common.solar.SolarHelmetSpec;
import com.ecolera.ecera.config.EceraConfig;
import com.machinera.mhera.industrial.Radiation;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * Rechargeable electric Solar Helmet implementing Machinera's {@code EuItem} &amp; {@code ArmorEffects.SuitPiece}
 * (Nano/Quantum suit completion, per-player sky state, strict charging priority, and full Quantum
 * Helmet abilities for Hybrid/Ultimate tiers).
 */
public class SolarHelmetItem extends ArmorItem implements EceraSolarHelmet {

    public static final String ENERGY_TAG = "EceraEnergy";

    private static final Map<UUID, Map<String, SolarHelmetEngine>> PLAYER_ENGINES =
            new ConcurrentHashMap<>();

    /** Releases cached per-player sky/tick state on player disconnect to prevent memory growth. */
    public static void clearPlayerEngine(UUID playerId) {
        if (playerId != null) {
            PLAYER_ENGINES.remove(playerId);
        }
    }

    private final SolarHelmetDefinition definition;
    private final String texturePath;

    public SolarHelmetItem(ArmorMaterial material, SolarHelmetSpec spec, String texturePath) {
        this(material, (SolarHelmetDefinition) spec, texturePath);
    }

    public SolarHelmetItem(
            ArmorMaterial material, SolarHelmetDefinition definition, String texturePath) {
        this(
                material,
                definition,
                texturePath,
                new Properties().stacksTo(1).durability(0).tab(Ecolera.TAB));
    }

    public SolarHelmetItem(
            ArmorMaterial material,
            SolarHelmetDefinition definition,
            String texturePath,
            Properties properties) {
        super(material, EquipmentSlot.HEAD, properties);
        this.definition = Objects.requireNonNull(definition, "definition");
        this.texturePath = Objects.requireNonNull(texturePath, "texturePath");
    }

    @Override
    public SolarHelmetDefinition helmetDefinition() {
        return definition;
    }

    public SolarHelmetSpec spec() {
        SolarHelmetSpec legacy = definition.legacySpec();
        return legacy != null ? legacy : SolarHelmetSpec.ADVANCED;
    }

    protected int configuredDayPower() {
        SolarHelmetSpec legacy = definition.legacySpec();
        if (legacy == SolarHelmetSpec.ADVANCED) {
            return EceraConfig.advancedHelmetGenDay();
        }
        if (legacy == SolarHelmetSpec.HYBRID) {
            return EceraConfig.hybridHelmetGenDay();
        }
        if (legacy == SolarHelmetSpec.ULTIMATE_HYBRID) {
            return EceraConfig.ultimateHelmetGenDay();
        }
        return definition.defaultDayPower();
    }

    protected int configuredNightPower() {
        SolarHelmetSpec legacy = definition.legacySpec();
        if (legacy == SolarHelmetSpec.ADVANCED) {
            return EceraConfig.advancedHelmetGenNight();
        }
        if (legacy == SolarHelmetSpec.HYBRID) {
            return EceraConfig.hybridHelmetGenNight();
        }
        if (legacy == SolarHelmetSpec.ULTIMATE_HYBRID) {
            return EceraConfig.ultimateHelmetGenNight();
        }
        return definition.defaultNightPower();
    }

    @Override
    public @Nullable String getArmorTexture(
            ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        if (texturePath.contains(":")) {
            return texturePath;
        }
        return Ecolera.MOD_ID + ":textures/models/armor/" + texturePath + "_layer_1.png";
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public <T extends LivingEntity> int damageItem(
            ItemStack stack, int amount, T entity, java.util.function.Consumer<T> onBroken) {
        return 0;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        double cap = eceraCapacity(stack);
        if (cap <= 0.0) {
            return 0;
        }
        return (int) Math.round(Math.min(1.0, eceraStored(stack) / cap) * 13.0);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x2CE6F5;
    }

    @Override
    public void fillItemCategory(CreativeModeTab tab, NonNullList<ItemStack> items) {
        if (!allowedIn(tab)) {
            return;
        }
        items.add(new ItemStack(this));
        ItemStack full = new ItemStack(this);
        eceraSetStored(full, eceraCapacity(full));
        items.add(full);
    }

    @Override
    public void onArmorTick(ItemStack stack, Level level, Player player) {
        if (level.isClientSide || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        SolarHelmetEngine engine = engineFor(player);
        BlockPos headPos = player.blockPosition().above();
        boolean hasSky = serverLevel.dimensionType().hasSkyLight();
        boolean seesSky = hasSky && serverLevel.canSeeSky(headPos);
        boolean isDay = serverLevel.isDay();
        boolean isRaining = serverLevel.isRaining() || serverLevel.isThundering();
        Biome biome = serverLevel.getBiome(headPos).value();
        boolean canRain = biome.getPrecipitation() != Biome.Precipitation.NONE;

        engine.tickGeneration(
                hasSky,
                seesSky,
                isDay,
                isRaining,
                canRain,
                EceraConfig.helmetsChargeArmorOnly(),
                (targetSlot, offerEu, helmetTier) ->
                        routeCharge(player, stack, targetSlot, offerEu, helmetTier));

        if (definition.hasQuantumAbilities() && player instanceof ServerPlayer serverPlayer) {
            applyQuantumAbilities(engine, stack, serverPlayer);
        }
    }

    private double routeCharge(
            Player player,
            ItemStack helmetStack,
            SolarHelmetEngine.ChargeTargetSlot targetSlot,
            double offerEu,
            int helmetTier) {
        return switch (targetSlot) {
            case FEET -> chargeIfValid(player.getItemBySlot(EquipmentSlot.FEET), offerEu, helmetTier);
            case LEGS -> chargeIfValid(player.getItemBySlot(EquipmentSlot.LEGS), offerEu, helmetTier);
            case CHEST -> {
                double accepted =
                        chargeIfValid(
                                player.getItemBySlot(EquipmentSlot.CHEST), offerEu, helmetTier);
                if (accepted < offerEu) {
                    accepted += chargeCuriosSlots(player, helmetStack, offerEu - accepted, helmetTier);
                }
                yield accepted;
            }
            case OFFHAND -> chargeIfValid(player.getOffhandItem(), offerEu, helmetTier);
            case MAIN -> {
                double remaining = offerEu;
                double total = 0.0;
                for (int i = 0; i < player.getInventory().items.size() && remaining > 0.0; i++) {
                    ItemStack invStack = player.getInventory().items.get(i);
                    if (invStack.isEmpty() || invStack == helmetStack) {
                        continue;
                    }
                    double accepted = chargeIfValid(invStack, remaining, helmetTier);
                    remaining -= accepted;
                    total += accepted;
                }
                yield total;
            }
            case SELF -> eceraCharge(helmetStack, offerEu, helmetTier, false, false);
        };
    }

    private static double chargeCuriosSlots(
            Player player, ItemStack helmetStack, double offerEu, int helmetTier) {
        if (offerEu <= 0.0 || !ModList.get().isLoaded("curios")) {
            return 0.0;
        }
        try {
            Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            Object helper = api.getMethod("getCuriosHelper").invoke(null);
            Object optHandler =
                    helper.getClass()
                            .getMethod("getEquippedCurios", LivingEntity.class)
                            .invoke(helper, player);
            Object resolved = optHandler.getClass().getMethod("resolve").invoke(optHandler);
            if (!(resolved instanceof java.util.Optional<?> optional) || optional.isEmpty()) {
                return 0.0;
            }
            Object itemHandler = optional.get();
            if (!(itemHandler instanceof net.minecraftforge.items.IItemHandler curiosInv)) {
                return 0.0;
            }
            double remaining = offerEu;
            double total = 0.0;
            for (int i = 0; i < curiosInv.getSlots() && remaining > 0.0; i++) {
                ItemStack stack = curiosInv.getStackInSlot(i);
                if (stack.isEmpty() || stack == helmetStack || stack.getCount() != 1) {
                    continue;
                }
                double accepted = chargeIfValid(stack, remaining, helmetTier);
                remaining -= accepted;
                total += accepted;
            }
            return total;
        } catch (Throwable ignored) {
            return 0.0;
        }
    }

    private static double chargeIfValid(ItemStack target, double offerEu, int helmetTier) {
        if (target.isEmpty() || target.getCount() != 1) {
            return 0.0;
        }
        return EceraEnergyHelper.chargeStack(target, offerEu, helmetTier, false);
    }

    private void applyQuantumAbilities(
            SolarHelmetEngine engine, ItemStack helmetStack, ServerPlayer player) {
        boolean hasWither = player.hasEffect(MobEffects.WITHER);
        boolean hasPoison = player.hasEffect(MobEffects.POISON);
        boolean hasRadiation = Radiation.has(player);
        int foodSlot = findFilledFoodCanSlot(player);

        var plan =
                engine.evaluateQuantumAbilities(
                        eceraStored(helmetStack),
                        player.getAirSupply(),
                        hasWither,
                        hasPoison,
                        hasRadiation,
                        player.getFoodData().getFoodLevel(),
                        foodSlot != Integer.MIN_VALUE);

        if (!plan.hasAnyAction()) {
            return;
        }
        double prior = eceraStored(helmetStack);
        if (prior < plan.totalEuCost()) {
            return;
        }
        eceraSetStored(helmetStack, prior - plan.totalEuCost());

        if (plan.refillOxygen()) {
            player.setAirSupply(SolarHelmetEngine.OXYGEN_REFILL_TARGET_AIR);
        }
        if (plan.cureWither()) {
            player.removeEffect(MobEffects.WITHER);
        }
        if (plan.curePoison()) {
            player.removeEffect(MobEffects.POISON);
        }
        if (plan.cureRadiation()) {
            Radiation.clear(player);
        }
        if (plan.autoFeed() && foodSlot != Integer.MIN_VALUE) {
            consumeOneFoodCan(player, foodSlot);
        }
    }

    private static int findFilledFoodCanSlot(Player player) {
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.isEmpty() && "mhera:filled_tin_can".equals(EceraBridgePlatform.itemId(offhand))) {
            return -1;
        }
        for (int i = 0; i < player.getInventory().items.size(); i++) {
            ItemStack item = player.getInventory().items.get(i);
            if (!item.isEmpty() && "mhera:filled_tin_can".equals(EceraBridgePlatform.itemId(item))) {
                return i;
            }
        }
        return Integer.MIN_VALUE;
    }

    private static void consumeOneFoodCan(ServerPlayer player, int slot) {
        ItemStack stack = slot == -1 ? player.getOffhandItem() : player.getInventory().items.get(slot);
        if (stack.isEmpty()) {
            return;
        }
        player.getFoodData().eat(1, 0.6f);
        stack.shrink(1);
        var emptyCan = EceraBridgePlatform.findItem("mhera:tin_can");
        if (emptyCan != null) {
            ItemStack remainder = new ItemStack(emptyCan);
            if (!player.getInventory().add(remainder)) {
                player.drop(remainder, false);
            }
        }
    }

    private SolarHelmetEngine engineFor(Player player) {
        var perPlayer =
                PLAYER_ENGINES.computeIfAbsent(player.getUUID(), ignored -> new HashMap<>());
        int day = configuredDayPower();
        int night = configuredNightPower();
        synchronized (perPlayer) {
            SolarHelmetEngine existing = perPlayer.get(definition.id());
            if (existing == null || existing.dayPower() != day || existing.nightPower() != night) {
                SolarHelmetEngine created =
                        new SolarHelmetEngine(
                                definition,
                                day,
                                night,
                                EceraConfigDefaults.SOLAR_SKY_CHECK_INTERVAL_TICKS);
                if (existing != null) {
                    created.restoreState(existing.skyCondition(), existing.tickCounter());
                }
                perPlayer.put(definition.id(), created);
                return created;
            }
            return existing;
        }
    }

    // ---- EceraElectricItem ----

    @Override
    public double eceraCapacity(ItemStack stack) {
        return definition.capacity();
    }

    @Override
    public double eceraTransferLimit(ItemStack stack) {
        return definition.transferLimit();
    }

    @Override
    public int eceraTier(ItemStack stack) {
        return definition.tier();
    }

    @Override
    public boolean eceraCanProvide(ItemStack stack) {
        return false;
    }

    @Override
    public double eceraStored(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(ENERGY_TAG)) {
            return 0.0;
        }
        double value = tag.getDouble(ENERGY_TAG);
        return Double.isFinite(value) ? Math.max(0.0, Math.min(eceraCapacity(stack), value)) : 0.0;
    }

    @Override
    public void eceraSetStored(ItemStack stack, double eu) {
        double clamped =
                Double.isFinite(eu) ? Math.max(0.0, Math.min(eceraCapacity(stack), eu)) : 0.0;
        stack.getOrCreateTag().putDouble(ENERGY_TAG, clamped);
    }

    @Override
    public double eceraCharge(
            ItemStack stack,
            double offer,
            int chargerTier,
            boolean ignoreLimit,
            boolean simulate) {
        if (!Double.isFinite(offer) || offer <= 0.0 || chargerTier < eceraTier(stack)) {
            return 0.0;
        }
        double stored = eceraStored(stack);
        double room = Math.max(0.0, eceraCapacity(stack) - stored);
        double capped = ignoreLimit ? offer : Math.min(offer, eceraTransferLimit(stack));
        double accepted = Math.min(room, capped);
        if (!simulate && accepted > 0.0) {
            eceraSetStored(stack, stored + accepted);
        }
        return accepted;
    }

    @Override
    public double eceraDischarge(
            ItemStack stack,
            double requested,
            int chargerTier,
            boolean ignoreLimit,
            boolean simulate) {
        return 0.0;
    }

    // ---- EceraArmorSuitBridge ----

    @Override
    public SuitClass eceraSuitClass(ItemStack stack) {
        return definition.hasQuantumAbilities() ? SuitClass.QUANTUM : SuitClass.NANO;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            @Nullable Level level,
            List<Component> tooltip,
            TooltipFlag flag) {
        tooltip.add(
                Component.translatable(
                                "tooltip.ecera.helmet.generation",
                                configuredDayPower(),
                                configuredNightPower())
                        .withStyle(ChatFormatting.YELLOW));
        tooltip.add(
                Component.translatable(
                                "tooltip.ecera.helmet.energy",
                                (long) Math.floor(eceraStored(stack)),
                                (long) eceraCapacity(stack),
                                definition.tier())
                        .withStyle(ChatFormatting.AQUA));
        tooltip.add(
                Component.translatable(
                                definition.hasQuantumAbilities()
                                        ? "tooltip.ecera.helmet.quantum_suit"
                                        : "tooltip.ecera.helmet.nano_suit")
                        .withStyle(ChatFormatting.GRAY));
        if (definition.isDyeable()) {
            tooltip.add(
                    Component.translatable("tooltip.ecera.helmet.dyeable")
                            .withStyle(ChatFormatting.DARK_AQUA));
        }
    }
}
