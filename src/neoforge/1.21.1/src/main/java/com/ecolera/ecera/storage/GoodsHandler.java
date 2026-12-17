package com.ecolera.ecera.storage;

import com.ecolera.ecera.common.giant.GiantCornerPort;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;

/** Sided item view for the counted storage ledger. */
final class GoodsHandler extends ItemPort implements IItemHandler {
    private GoodsHandler(StorageUnit unit, Direction side, GiantCornerPort port) {
        super(unit, side, port);
    }

    static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                StorageRegistry.TYPE.get(),
                (unit, side) -> {
                    var port = unit.connectedPort(side);
                    return port == null ? null : new GoodsHandler(unit, side, port);
                });
    }
}
