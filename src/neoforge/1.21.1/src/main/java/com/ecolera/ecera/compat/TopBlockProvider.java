package com.ecolera.ecera.compat;

import com.ecolera.ecera.Ecolera;
import net.minecraft.resources.ResourceLocation;

/** NeoForge 1.21.1 The One Probe provider returning a {@link ResourceLocation} ID. */
final class TopBlockProvider extends TopCompat.BaseProvider {

    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(Ecolera.MOD_ID, "machine_info");

    @Override
    public ResourceLocation getID() {
        return ID;
    }
}
