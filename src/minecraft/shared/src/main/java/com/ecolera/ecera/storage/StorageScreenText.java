package com.ecolera.ecera.storage;

import net.minecraft.network.chat.Component;

final class StorageScreenText {
    private StorageScreenText() {}

    static Component key(String name) {
        return Component.translatable("gui.ecera.storage." + name);
    }
}
