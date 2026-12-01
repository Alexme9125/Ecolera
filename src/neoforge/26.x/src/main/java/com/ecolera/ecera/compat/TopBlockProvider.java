package com.ecolera.ecera.compat;

import com.ecolera.ecera.Ecolera;
import net.minecraft.resources.Identifier;

/** NeoForge 26.x The One Probe provider returning an {@link Identifier} ID. */
final class TopBlockProvider extends TopCompat.BaseProvider {

    private static final Identifier ID =
            Identifier.fromNamespaceAndPath(Ecolera.MOD_ID, "machine_info");

    @Override
    public Identifier getID() {
        return ID;
    }
}
