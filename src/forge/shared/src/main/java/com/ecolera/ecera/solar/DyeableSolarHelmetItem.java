package com.ecolera.ecera.solar;

import com.ecolera.ecera.Ecolera;
import com.ecolera.ecera.common.solar.SolarHelmetDefinition;
import com.ecolera.ecera.common.solar.SolarHelmetSpec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Dyeable Solar Helmet (Hybrid & Ultimate Hybrid tiers) implementing {@link DyeableLeatherItem}
 * with default white tint (preserving original pixel art when undyed) and overlay armor texture.
 */
public class DyeableSolarHelmetItem extends SolarHelmetItem implements DyeableLeatherItem {

    private static final int DEFAULT_UNDYED_COLOR = 0xFFFFFF;
    private final String baseTextureName;

    public DyeableSolarHelmetItem(
            ArmorMaterial material, SolarHelmetSpec spec, String baseTextureName) {
        this(material, (SolarHelmetDefinition) spec, baseTextureName);
    }

    public DyeableSolarHelmetItem(
            ArmorMaterial material, SolarHelmetDefinition definition, String baseTextureName) {
        super(material, definition, baseTextureName);
        this.baseTextureName = baseTextureName;
    }

    public DyeableSolarHelmetItem(
            ArmorMaterial material,
            SolarHelmetDefinition definition,
            String baseTextureName,
            Properties properties) {
        super(material, definition, baseTextureName, properties);
        this.baseTextureName = baseTextureName;
    }

    @Override
    public int getColor(ItemStack stack) {
        CompoundTag display = stack.getTagElement(TAG_DISPLAY);
        return display != null && display.contains(TAG_COLOR, 99)
                ? display.getInt(TAG_COLOR)
                : DEFAULT_UNDYED_COLOR;
    }

    @Override
    public @Nullable String getArmorTexture(
            ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        String suffix = "overlay".equals(type) ? "_layer_1_overlay.png" : "_layer_1.png";
        return Ecolera.MOD_ID + ":textures/models/armor/" + baseTextureName + suffix;
    }
}
