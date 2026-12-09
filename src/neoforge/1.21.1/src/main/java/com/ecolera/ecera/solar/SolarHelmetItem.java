package com.ecolera.ecera.solar;

import com.ecolera.ecera.api.EceraSolarHelmet;
import com.ecolera.ecera.common.solar.SolarHelmetDefinition;
import com.ecolera.ecera.common.solar.SolarHelmetSpec;
import java.util.Objects;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;

/**
 * NeoForge 1.21.1 Solar Helmet item (built-in or addon {@link SolarHelmetDefinition}) implementing
 * {@link EceraSolarHelmet}.
 */
public class SolarHelmetItem extends ArmorItem implements EceraSolarHelmet {

    private final SolarHelmetDefinition definition;

    public SolarHelmetItem(
            SolarHelmetSpec spec, Holder<ArmorMaterial> material, Properties properties) {
        this((SolarHelmetDefinition) spec, material, properties);
    }

    public SolarHelmetItem(
            SolarHelmetDefinition definition,
            Holder<ArmorMaterial> material,
            Properties properties) {
        super(material, ArmorItem.Type.HELMET, properties.stacksTo(1));
        this.definition = Objects.requireNonNull(definition, "definition");
    }

    @Override
    public SolarHelmetDefinition helmetDefinition() {
        return definition;
    }

    public SolarHelmetSpec spec() {
        SolarHelmetSpec legacy = definition.legacySpec();
        return legacy != null ? legacy : SolarHelmetSpec.ADVANCED;
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }

    @Override
    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        return true;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return SolarHelmetLogic.barWidth(stack, definition);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return SolarHelmetLogic.BAR_COLOR;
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
        return SolarHelmetLogic.stored(stack, definition);
    }

    @Override
    public void eceraSetStored(ItemStack stack, double eu) {
        SolarHelmetLogic.setStored(stack, definition, eu);
    }

    @Override
    public double eceraCharge(
            ItemStack stack,
            double offer,
            int chargerTier,
            boolean ignoreLimit,
            boolean simulate) {
        return SolarHelmetLogic.charge(stack, definition, offer, chargerTier, ignoreLimit, simulate);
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
        return SolarHelmetLogic.suitClass(definition);
    }
}
