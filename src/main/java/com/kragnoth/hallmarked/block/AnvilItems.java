package com.kragnoth.hallmarked.block;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** The Assay Anvil's two slots (equipment, material) on the 26.1 transfer API. */
public class AnvilItems extends ItemStacksResourceHandler {
    public AnvilItems() {
        super(2);
    }

    @Override
    protected int getCapacity(int index, ItemResource resource) {
        return index == AssayAnvilBlockEntity.SLOT_EQUIPMENT ? 1 : super.getCapacity(index, resource);
    }

    public ItemStack stack(int index) {
        return ItemUtil.getStack(this, index);
    }

    public void setStack(int index, ItemStack stack) {
        set(index, ItemResource.of(stack), stack.getCount());
    }

    /** Removes up to {@code amount} from a slot directly (no transaction; for menu logic on the server thread). */
    public void shrink(int index, int amount) {
        ItemStack s = stack(index);
        s.shrink(amount);
        setStack(index, s);
    }

    /** Automation view: hoppers/pipes may insert into either slot but never extract (keeps the station a sink). */
    public ResourceHandler<ItemResource> insertOnly() {
        return new DelegatingResourceHandler<>(this) {
            @Override
            public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
                return 0;
            }

            @Override
            public int extract(ItemResource resource, int amount, TransactionContext transaction) {
                return 0;
            }
        };
    }
}
