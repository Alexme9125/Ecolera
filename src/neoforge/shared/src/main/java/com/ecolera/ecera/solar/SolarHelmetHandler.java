package com.ecolera.ecera.solar;

import com.ecolera.ecera.api.EceraSolarHelmet;
import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.solar.SolarHelmetDefinition;
import com.ecolera.ecera.common.solar.SolarHelmetEngine;
import com.ecolera.ecera.common.solar.SolarTier;
import com.ecolera.ecera.config.EceraConfig;
import com.ecolera.ecera.gas.GasMachineBlock;
import com.ecolera.ecera.giant.GiantGasModule;
import com.ecolera.ecera.giant.GiantUnitBlock;
import com.ecolera.ecera.kinetic.AdvancedKineticBlock;
import com.ecolera.ecera.kinetic.IridiumRotorItem;
import com.machinera.mhera.power.EuItems;
import com.machinera.mhera.industrial.Radiation;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Runtime gameplay handlers for the three Solar Helmets and all Solar/Kinetic item tooltips:
 *
 * <ul>
 *   <li>Per-player isolated {@link SolarHelmetEngine} sky checks &amp; charging priority
 *       ({@code feet -> legs -> chest -> offhand -> main -> self}).
 *   <li>Full Quantum Helmet abilities on Hybrid &amp; Ultimate helmets (underwater oxygen refill,
 *       Poison/Wither/IC2 Radiation clearing, auto-feeding {@code mhera:filled_tin_can}).
 *   <li>Shapeless Hybrid → Ultimate upgrade dye color &amp; EU preservation.
 *   <li>Armor defense attributes &amp; rich tooltips across 1.21.1 and 26.x.
 * </ul>
 */
public final class SolarHelmetHandler {

    private static final Map<UUID, TrackedHelmet> PLAYER_ENGINES = new ConcurrentHashMap<>();
    private static volatile boolean curiosProbeAttempted;
    private static volatile Method curiosGetInventory;
    private static volatile Method curiosGetEquipped;

    private record TrackedHelmet(
            SolarHelmetDefinition definition,
            int dayPower,
            int nightPower,
            SolarHelmetEngine engine) {}

    private SolarHelmetHandler() {}

    /** Subscribes solar helmet gameplay, attribute, and tooltip listeners. */
    public static void install(IEventBus gameBus) {
        gameBus.addListener(PlayerTickEvent.Post.class, SolarHelmetHandler::onPlayerTick);
        gameBus.addListener(
                PlayerEvent.PlayerLoggedOutEvent.class,
                event -> PLAYER_ENGINES.remove(event.getEntity().getUUID()));
        gameBus.addListener(
                ItemAttributeModifierEvent.class, SolarHelmetHandler::onArmorAttributes);
        gameBus.addListener(ItemTooltipEvent.class, SolarHelmetHandler::onItemTooltip);
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        if (!(head.getItem() instanceof EceraSolarHelmet helmet)) {
            PLAYER_ENGINES.remove(player.getUUID());
            return;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }

        SolarHelmetDefinition def = helmet.helmetDefinition();
        SolarHelmetEngine engine = engineFor(player.getUUID(), def);

        boolean hasSky = level.dimensionType().hasSkyLight();
        var headPos = player.blockPosition().above();
        boolean seesSky = level.canSeeSky(headPos);
        boolean isDay = SolarPlatform.isDay(level);
        boolean isRaining = level.isRaining() || level.isThundering();
        boolean canRain = level.getBiome(player.blockPosition()).value().hasPrecipitation();

        engine.tickGeneration(
                hasSky,
                seesSky,
                isDay,
                isRaining,
                canRain,
                EceraConfig.helmetsChargeArmorOnly(),
                (slot, offerEu, helmetTier) ->
                        routeCharge(player, head, helmet, slot, offerEu, helmetTier));

        if (def.hasQuantumAbilities()) {
            applyQuantumAbilities(player, head, helmet, engine);
        }
    }

    private static SolarHelmetEngine engineFor(UUID playerId, SolarHelmetDefinition def) {
        int day = SolarHelmetLogic.configuredDayPower(def);
        int night = SolarHelmetLogic.configuredNightPower(def);
        return PLAYER_ENGINES
                .compute(
                        playerId,
                        (id, existing) -> {
                            if (existing != null
                                    && existing.definition().id().equals(def.id())
                                    && existing.dayPower() == day
                                    && existing.nightPower() == night) {
                                return existing;
                            }
                            return new TrackedHelmet(
                                    def,
                                    day,
                                    night,
                                    new SolarHelmetEngine(
                                            def,
                                            day,
                                            night,
                                            EceraConfigDefaults.SOLAR_SKY_CHECK_INTERVAL_TICKS));
                        })
                .engine();
    }

    private static double routeCharge(
            ServerPlayer player,
            ItemStack headStack,
            EceraSolarHelmet helmet,
            SolarHelmetEngine.ChargeTargetSlot target,
            double offerEu,
            int helmetTier) {
        return switch (target) {
            case FEET -> chargeStack(player.getItemBySlot(EquipmentSlot.FEET), offerEu, helmetTier);
            case LEGS -> chargeStack(player.getItemBySlot(EquipmentSlot.LEGS), offerEu, helmetTier);
            case CHEST ->
                    chargeStack(player.getItemBySlot(EquipmentSlot.CHEST), offerEu, helmetTier);
            case OFFHAND -> chargeStack(player.getOffhandItem(), offerEu, helmetTier);
            case MAIN -> chargeMainInventory(player, offerEu, helmetTier);
            case SELF -> helmet.eceraCharge(headStack, offerEu, helmetTier, false, false);
        };
    }

    private static double chargeStack(ItemStack stack, double offerEu, int tier) {
        if (stack.isEmpty() || offerEu <= 0.0) {
            return 0.0;
        }
        return EuItems.charge(stack, offerEu, tier);
    }

    private static double chargeMainInventory(ServerPlayer player, double offerEu, int tier) {
        double remaining = offerEu;
        if (remaining > 0.0) {
            remaining -= chargeOptionalCurios(player, remaining, tier);
        }
        var inv = player.getInventory();
        int mainSize = Math.min(36, inv.getContainerSize());
        for (int i = 0; i < mainSize && remaining > 0.0; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty()) {
                double accepted = EuItems.charge(stack, remaining, tier);
                if (accepted > 0.0) {
                    remaining -= accepted;
                }
            }
        }
        return offerEu - remaining;
    }

    /** Optionally charges electric items equipped in Curios slots when Curios is installed. */
    private static double chargeOptionalCurios(ServerPlayer player, double offerEu, int tier) {
        if (offerEu <= 0.0 || !ModList.get().isLoaded("curios")) {
            return 0.0;
        }
        if (!curiosProbeAttempted) {
            curiosProbeAttempted = true;
            try {
                Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
                curiosGetInventory = api.getMethod("getCuriosInventory", LivingEntity.class);
            } catch (Throwable ignored) {
                curiosGetInventory = null;
            }
        }
        Method getInv = curiosGetInventory;
        if (getInv == null) {
            return 0.0;
        }
        try {
            Object optObj = getInv.invoke(null, player);
            if (!(optObj instanceof Optional<?> opt) || opt.isEmpty()) {
                return 0.0;
            }
            Object handler = opt.get();
            Method getEquipped = curiosGetEquipped;
            if (getEquipped == null) {
                getEquipped = handler.getClass().getMethod("getEquippedCurios");
                curiosGetEquipped = getEquipped;
            }
            Object equipped = getEquipped.invoke(handler);
            if (equipped == null) {
                return 0.0;
            }
            Method getSlots = equipped.getClass().getMethod("getSlots");
            Method getStack = equipped.getClass().getMethod("getStackInSlot", int.class);
            int slots = (int) getSlots.invoke(equipped);
            double remaining = offerEu;
            for (int i = 0; i < slots && remaining > 0.0; i++) {
                Object rawStack = getStack.invoke(equipped, i);
                if (rawStack instanceof ItemStack stack && !stack.isEmpty()) {
                    double accepted = EuItems.charge(stack, remaining, tier);
                    if (accepted > 0.0) {
                        remaining -= accepted;
                    }
                }
            }
            return offerEu - remaining;
        } catch (Throwable ignored) {
            curiosGetInventory = null;
            return 0.0;
        }
    }

    private static void applyQuantumAbilities(
            ServerPlayer player,
            ItemStack headStack,
            EceraSolarHelmet helmet,
            SolarHelmetEngine engine) {
        double storedEu = helmet.eceraStored(headStack);
        if (storedEu <= 0.0) {
            return;
        }

        int air = player.getAirSupply();
        boolean hasWither = player.hasEffect(MobEffects.WITHER);
        boolean hasPoison = player.hasEffect(MobEffects.POISON);
        boolean hasRadiation = Radiation.has(player);
        int foodLevel = player.getFoodData().getFoodLevel();
        ItemStack filledCan = findFilledCan(player);

        var plan =
                engine.evaluateQuantumAbilities(
                        storedEu,
                        air,
                        hasWither,
                        hasPoison,
                        hasRadiation,
                        foodLevel,
                        !filledCan.isEmpty());
        if (!plan.hasAnyAction()) {
            return;
        }

        double spent = 0.0;
        if (plan.refillOxygen()) {
            player.setAirSupply(SolarHelmetEngine.OXYGEN_REFILL_TARGET_AIR);
            spent += SolarHelmetEngine.OXYGEN_REFILL_EU_COST;
        }
        if (plan.cureWither()) {
            player.removeEffect(MobEffects.WITHER);
            spent += SolarHelmetEngine.CURE_WITHER_EU_COST;
        }
        if (plan.curePoison()) {
            player.removeEffect(MobEffects.POISON);
            spent += SolarHelmetEngine.CURE_POISON_EU_COST;
        }
        if (plan.cureRadiation()) {
            Radiation.clear(player);
            spent += SolarHelmetEngine.CURE_RADIATION_EU_COST;
        }
        if (plan.autoFeed() && !filledCan.isEmpty()) {
            filledCan.shrink(1);
            player.getFoodData().eat(1, 0.6F);
            Item emptyCan = SolarPlatform.findItem("mhera:tin_can");
            if (emptyCan != null && emptyCan != Items.AIR) {
                ItemStack tin = new ItemStack(emptyCan);
                if (!player.getInventory().add(tin)) {
                    player.drop(tin, false);
                }
            }
            spent += SolarHelmetEngine.AUTO_FEED_EU_COST;
        }

        if (spent > 0.0) {
            helmet.eceraSetStored(headStack, storedEu - spent);
        }
    }

    private static ItemStack findFilledCan(ServerPlayer player) {
        Item filledCanItem = SolarPlatform.findItem("mhera:filled_tin_can");
        if (filledCanItem == null || filledCanItem == Items.AIR) {
            return ItemStack.EMPTY;
        }
        ItemStack offhand = player.getOffhandItem();
        if (offhand.is(filledCanItem) && !offhand.isEmpty()) {
            return offhand;
        }
        var inv = player.getInventory();
        int mainSize = Math.min(36, inv.getContainerSize());
        for (int i = 0; i < mainSize; i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.is(filledCanItem) && !stack.isEmpty()) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * Copies stored EU (and leather dye color when both helmets are dyeable) from any source
     * {@link EceraSolarHelmet} onto any compatible target {@link EceraSolarHelmet} inside
     * {@link SolarHelmetUpgradeRecipe}.
     */
    public static void copyHelmetUpgradeData(ItemStack inputHelmet, ItemStack outputHelmet) {
        if (inputHelmet.isEmpty() || outputHelmet.isEmpty()) {
            return;
        }
        if (!(inputHelmet.getItem() instanceof EceraSolarHelmet inHelmet)
                || !(outputHelmet.getItem() instanceof EceraSolarHelmet outHelmet)) {
            return;
        }
        if (!inHelmet.canInheritUpgradeDataTo(outputHelmet)) {
            return;
        }
        if (inHelmet.helmetDefinition().isDyeable() && outHelmet.helmetDefinition().isDyeable()) {
            var dyed = inputHelmet.get(DataComponents.DYED_COLOR);
            if (dyed != null) {
                outputHelmet.set(DataComponents.DYED_COLOR, dyed);
            }
        }
        double priorEu = inHelmet.eceraStored(inputHelmet);
        if (priorEu > 0.0) {
            outHelmet.eceraSetStored(outputHelmet, priorEu);
        }
    }

    private static void onArmorAttributes(ItemAttributeModifierEvent event) {
        if (!(event.getItemStack().getItem() instanceof EceraSolarHelmet helmet)) {
            return;
        }
        boolean quantum = helmet.helmetDefinition().hasQuantumAbilities();
        double armor = 3.0;
        double toughness = quantum ? 3.0 : 2.0;
        event.addModifier(
                Attributes.ARMOR,
                SolarPlatform.armorModifier("solar_helmet_armor", armor),
                EquipmentSlotGroup.HEAD);
        event.addModifier(
                Attributes.ARMOR_TOUGHNESS,
                SolarPlatform.armorModifier("solar_helmet_toughness", toughness),
                EquipmentSlotGroup.HEAD);
    }

    private static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        List<Component> tooltip = event.getToolTip();
        if (stack.getItem() instanceof EceraSolarHelmet helmet) {
            SolarHelmetDefinition def = helmet.helmetDefinition();
            tooltip.add(
                    Component.translatable(
                                    "tooltip.ecera.helmet.energy",
                                    EceraDataSync.formatInt(Math.round(helmet.eceraStored(stack))),
                                    EceraDataSync.formatInt(def.capacity()),
                                    def.tier())
                            .withStyle(ChatFormatting.AQUA));
            tooltip.add(
                    Component.translatable(
                                    "tooltip.ecera.helmet.generation",
                                    EceraDataSync.formatInt(SolarHelmetLogic.configuredDayPower(def)),
                                    EceraDataSync.formatInt(
                                            SolarHelmetLogic.configuredNightPower(def)))
                            .withStyle(ChatFormatting.GOLD));
            return;
        }
        if (stack.getItem() instanceof IridiumRotorItem) {
            int max =
                    stack.getMaxDamage() > 0
                            ? stack.getMaxDamage()
                            : EceraConfigDefaults.IRIDIUM_ROTOR_MAX_DURABILITY;
            int remaining = Math.max(0, max - stack.getDamageValue());
            tooltip.add(
                    Component.translatable(
                                    "tooltip.ecera.iridium_rotor.stats",
                                    EceraConfigDefaults.IRIDIUM_ROTOR_RATING,
                                    EceraConfigDefaults.IRIDIUM_ROTOR_MAX_SAFE_WIND)
                            .withStyle(ChatFormatting.AQUA));
            tooltip.add(
                    Component.translatable(
                                    "tooltip.ecera.iridium_rotor.durability",
                                    EceraDataSync.formatInt(remaining),
                                    EceraDataSync.formatInt(max),
                                    String.format(Locale.ROOT, "%.1f", remaining / 3600.0))
                            .withStyle(ChatFormatting.GRAY));
            return;
        }
        if (stack.getItem() instanceof IrradiantUraniumRodItem) {
            int max = EceraConfigDefaults.IRRADIANT_URANIUM_ROD_MAX_CYCLES;
            int remaining = IrradiantUraniumRodItem.remainingCycles(stack);
            int soloEu = (int) Math.round(EceraConfigDefaults.IRRADIANT_URANIUM_ROD_EU_PER_PULSE);
            int soloHeat =
                    (int)
                            Math.round(
                                    EceraConfigDefaults.IRRADIANT_URANIUM_ROD_HEAT_MULTIPLIER
                                            * 2.0);
            tooltip.add(
                    Component.translatable(
                                    "tooltip.ecera.irradiant_uranium_rod.output", soloEu, soloHeat)
                            .withStyle(ChatFormatting.GOLD));
            tooltip.add(
                    Component.translatable(
                                    "tooltip.ecera.irradiant_uranium_rod.cycles",
                                    EceraDataSync.formatInt(remaining),
                                    EceraDataSync.formatInt(max))
                            .withStyle(ChatFormatting.AQUA));
            tooltip.add(
                    Component.translatable("tooltip.ecera.irradiant_uranium_rod.hint")
                            .withStyle(ChatFormatting.GRAY));
            return;
        }
        if (stack.getItem() instanceof BlockItem blockItem) {
            var block = blockItem.getBlock();
            if (block instanceof SolarPanelBlock solarBlock) {
                var tierSpec = solarBlock.getSolarTierSpec();
                int day = SolarPanelBlockEntity.configuredDayPower(tierSpec);
                int night = SolarPanelBlockEntity.configuredNightPower(tierSpec);
                int cap = SolarPanelBlockEntity.configuredStorage(tierSpec);
                int outTier = SolarPanelBlockEntity.configuredTier(tierSpec);
                tooltip.add(
                        Component.translatable(
                                        "tooltip.ecera.solar.generation",
                                        EceraDataSync.formatInt(day),
                                        EceraDataSync.formatInt(night))
                                .withStyle(ChatFormatting.GOLD));
                tooltip.add(
                        Component.translatable(
                                        "tooltip.ecera.solar.storage",
                                        EceraDataSync.formatInt(cap),
                                        outTier,
                                        EceraDataSync.formatInt(
                                                Math.round(SolarTier.packetSize(outTier))))
                                .withStyle(ChatFormatting.AQUA));
                appendElectricalLine(tooltip, outTier);
            } else if (block instanceof QuantumGeneratorBlock) {
                tooltip.add(
                        Component.translatable("tooltip.ecera.electrical.machine", "1-6", "32-32768")
                                .withStyle(ChatFormatting.GRAY));
            } else if (block instanceof MolecularTransformerBlock) {
                tooltip.add(
                        Component.translatable("tooltip.ecera.electrical.unlimited")
                                .withStyle(ChatFormatting.GRAY));
            } else if (block instanceof GiantUnitBlock) {
                appendElectricalLine(tooltip, Math.max(1, EceraConfig.giantBaseTier()));
            } else if (block instanceof GasMachineBlock.Electric) {
                int tier = block == GiantGasModule.GAS_GENERATOR.get() ? 2 : 1;
                appendElectricalLine(tooltip, tier);
            } else if (block instanceof AdvancedKineticBlock kineticBlock) {
                tooltip.add(
                        Component.translatable(kineticBlock.getKineticTierSpec().tooltipKey())
                                .withStyle(ChatFormatting.AQUA));
            }
        }
    }

    private static void appendElectricalLine(List<Component> tooltip, int tier) {
        long maxVoltage = Math.round(SolarTier.packetSize(tier));
        tooltip.add(
                Component.translatable(
                                "tooltip.ecera.electrical.machine",
                                Integer.toString(tier),
                                Long.toString(maxVoltage))
                        .withStyle(ChatFormatting.GRAY));
    }
}
