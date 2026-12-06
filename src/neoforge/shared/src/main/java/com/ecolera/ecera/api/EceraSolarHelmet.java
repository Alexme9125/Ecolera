package com.ecolera.ecera.api;

import com.ecolera.ecera.bridge.EceraArmorSuitBridge;
import com.ecolera.ecera.bridge.EceraElectricItem;
import com.ecolera.ecera.common.solar.SolarHelmetDefinition;
import net.minecraft.world.item.ItemStack;

/**
 * Public contract for Ecolera and third-party addon Solar Helmets.
 *
 * <p>Implementing this interface automatically enables Solar Panel charge-tier relaxation,
 * per-player sky EU generation, optional Quantum Helmet abilities, armor defense modifiers,
 * tooltips, and EU/dye inheritance across {@code ecera:solar_helmet_upgrade} recipes.
 */
public interface EceraSolarHelmet extends EceraElectricItem, EceraArmorSuitBridge {

    /** Returns the open {@link SolarHelmetDefinition} describing this solar helmet. */
    SolarHelmetDefinition helmetDefinition();

    /** Returns {@code true} if Ecolera Solar Panels may charge this helmet regardless of panel tier. */
    default boolean relaxesSolarPanelChargeTier() {
        return true;
    }

    /**
     * Returns {@code true} if stored EU (and dye color when both are dyeable) may be inherited from
     * this helmet onto {@code target} in a {@code ecera:solar_helmet_upgrade} crafting recipe.
     */
    default boolean canInheritUpgradeDataTo(ItemStack target) {
        return target != null && !target.isEmpty() && target.getItem() instanceof EceraSolarHelmet;
    }
}
