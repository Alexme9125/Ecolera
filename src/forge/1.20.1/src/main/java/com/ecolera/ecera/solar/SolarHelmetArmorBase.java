package com.ecolera.ecera.solar;

import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;

/** Forge 1.20.1 {@link ArmorItem} base bridging {@link ArmorItem.Type#HELMET}. */
public abstract class SolarHelmetArmorBase extends ArmorItem {

    protected SolarHelmetArmorBase(ArmorMaterial material, Properties properties) {
        super(material, ArmorItem.Type.HELMET, properties);
    }

    protected abstract void fillChargedCreativeVariant(ItemStack fullStack);
}
