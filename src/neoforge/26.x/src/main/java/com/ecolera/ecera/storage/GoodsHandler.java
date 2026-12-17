package com.ecolera.ecera.storage;

import java.util.ArrayList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** All faces of the same core share a journal, including nested transactions across ports. */
record GoodsHandler(ItemPort view) implements ResourceHandler<ItemResource> {
    static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                Capabilities.Item.BLOCK,
                StorageRegistry.TYPE.get(),
                (unit, side) -> {
                    var port = unit.connectedPort(side);
                    return port == null ? null : new GoodsHandler(new ItemPort(unit, side, port));
                });
    }

    static final class Journal extends SnapshotJournal<Integer> {
        private final StorageUnit core;
        private final ArrayList<Runnable> undo = new ArrayList<>();

        Journal(StorageUnit core) {
            this.core = core;
        }

        void changing(ItemResource resource, TransactionContext tx) {
            updateSnapshots(tx);
            undo.add(core.ledger.entries.itemUndo(new ItemLedger.Key(resource.toStack(1))));
        }

        @Override
        protected Integer createSnapshot() {
            return undo.size();
        }

        @Override
        protected void revertToSnapshot(Integer start) {
            while (undo.size() > start) undo.remove(undo.size() - 1).run();
        }

        @Override
        protected void onRootCommit(Integer start) {
            undo.clear();
            core.setChanged();
        }
    }

    @Override
    public int size() {
        return view.getSlots();
    }

    @Override
    public ItemResource getResource(int slot) {
        var stack = view.getStackInSlot(slot);
        return stack.isEmpty() ? ItemResource.EMPTY : ItemResource.of(stack);
    }

    @Override
    public long getAmountAsLong(int slot) {
        return view.getStackInSlot(slot).getCount();
    }

    @Override
    public long getCapacityAsLong(int slot, ItemResource resource) {
        if (slot < 0 || slot >= size()) return 0;
        return resource.isEmpty() ? view.getSlotLimit(slot) : resource.toStack(1).getMaxStackSize();
    }

    @Override
    public boolean isValid(int slot, ItemResource resource) {
        return !resource.isEmpty() && view.isItemValid(slot, resource.toStack(1));
    }

    @Override
    public int insert(int slot, ItemResource resource, int amount, TransactionContext tx) {
        if (resource.isEmpty() || amount <= 0) return 0;
        var sample = resource.toStack(1);
        int moved = view.insert(slot, sample, amount, true);
        if (moved <= 0) return 0;
        var core = view.owner();
        core.journal().changing(resource, tx);
        return view.insert(slot, sample, moved, false);
    }

    @Override
    public int extract(int slot, ItemResource resource, int amount, TransactionContext tx) {
        if (resource.isEmpty() || amount <= 0 || !resource.equals(getResource(slot))) return 0;
        var core = view.owner();
        core.journal().changing(resource, tx);
        return view.take(slot, amount, false).getCount();
    }
}
