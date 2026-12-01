package com.ecolera.ecera.bridge;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Implemented by Ecolera armor items that count as Machinera Nano or Quantum armor pieces for
 * complete-suit damage absorption and powered-suit bonuses.
 *
 * <p>Hooked into {@code com.machinera.mhera.equipment.ArmorEffects} via Mixin.
 */
public interface EceraArmorSuitBridge {

    /** Equivalent Machinera powered armor suit tier. */
    enum SuitClass {
        NONE,
        NANO,
        QUANTUM
    }

    /** Returns the Machinera suit class this armor stack participates in. */
    SuitClass eceraSuitClass(ItemStack stack);

    /**
     * Returns the equipment slot this armor item occupies when validating a complete 4-piece suit.
     * Defaults to {@link EquipmentSlot#HEAD} for solar helmets.
     */
    default EquipmentSlot eceraArmorSlot(ItemStack stack) {
        return EquipmentSlot.HEAD;
    }
}
