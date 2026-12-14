package com.kragnoth.hallmarked.compat;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * 26.1.2: item capabilities are {@code ResourceHandler<ItemResource>} (transfer API). This exposes an old-style
 * IItemHandler view through it: changes are made right away and undone from a snapshot of {@code storage} if the
 * transaction is aborted. {@code view} decides what is allowed (e.g. insert-only); {@code storage} is the real
 * inventory that gets snapshotted.
 */
public final class LegacyItemHandlerResource extends SnapshotJournal<ItemStack[]> implements ResourceHandler<ItemResource> {

	private final IItemHandler view;
	private final IItemHandlerModifiable storage;

	public LegacyItemHandlerResource(IItemHandler view, IItemHandlerModifiable storage) {
		this.view = view;
		this.storage = storage;
	}

	@Override
	protected ItemStack[] createSnapshot() {
		ItemStack[] copy = new ItemStack[storage.getSlots()];
		for (int i = 0; i < copy.length; i++) copy[i] = storage.getStackInSlot(i).copy();
		return copy;
	}

	@Override
	protected void revertToSnapshot(ItemStack[] snapshot) {
		for (int i = 0; i < snapshot.length; i++) storage.setStackInSlot(i, snapshot[i]);
	}

	@Override
	public int size() {
		return view.getSlots();
	}

	@Override
	public ItemResource getResource(int index) {
		return ItemResource.of(view.getStackInSlot(index));
	}

	@Override
	public long getAmountAsLong(int index) {
		return view.getStackInSlot(index).getCount();
	}

	@Override
	public long getCapacityAsLong(int index, ItemResource resource) {
		return resource.isEmpty() ? view.getSlotLimit(index)
			: Math.min(view.getSlotLimit(index), resource.toStack().getMaxStackSize());
	}

	@Override
	public boolean isValid(int index, ItemResource resource) {
		return view.isItemValid(index, resource.toStack());
	}

	@Override
	public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
		if (resource.isEmpty() || amount <= 0) return 0;
		ItemStack stack = resource.toStack(amount);
		int accepted = amount - view.insertItem(index, stack, true).getCount();
		if (accepted <= 0) return 0;
		updateSnapshots(transaction);
		view.insertItem(index, resource.toStack(accepted), false);
		return accepted;
	}

	@Override
	public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
		if (resource.isEmpty() || amount <= 0 || !resource.matches(view.getStackInSlot(index))) return 0;
		int available = view.extractItem(index, amount, true).getCount();
		if (available <= 0) return 0;
		updateSnapshots(transaction);
		view.extractItem(index, available, false);
		return available;
	}
}
