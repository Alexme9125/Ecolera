package com.ecolera.ecera.solar;

import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/** Forge 1.19.2 {@link ArmorItem} base bridging {@link EquipmentSlot#HEAD} and creative tab variants. */
public abstract class SolarHelmetArmorBase extends ArmorItem {

    protected SolarHelmetArmorBase(ArmorMaterial material, Properties properties) {
        super(material, EquipmentSlot.HEAD, properties);
    }

    protected abstract void fillChargedCreativeVariant(ItemStack fullStack);

    @Override
    public void fillItemCategory(CreativeModeTab tab, NonNullList<ItemStack> items) {
        if (!allowedIn(tab)) {
            return;
        }
        items.add(new ItemStack(this));
        ItemStack full = new ItemStack(this);
        fillChargedCreativeVariant(full);
        items.add(full);
    }
}
