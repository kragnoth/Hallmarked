package com.kragnoth.hallmarked.block;

import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import com.kragnoth.hallmarked.menu.AssayAnvilMenu;
import com.kragnoth.hallmarked.registry.HMRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

public class AssayAnvilBlockEntity extends BlockEntity implements MenuProvider {
    public static final int SLOT_EQUIPMENT = 0;
    public static final int SLOT_MATERIAL = 1;

    private final AnvilItems items = new AnvilItems() {
        @Override
        protected void onContentsChanged(int index, ItemStack previous) {
            setChanged();
            if (level != null && !level.isClientSide()) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }
    };

    private final ResourceHandler<ItemResource> automation = items.insertOnly();

    public AssayAnvilBlockEntity(BlockPos pos, BlockState state) {
        super(HMRegistries.ASSAY_ANVIL_BE.get(), pos, state);
    }

    public AnvilItems items() {
        return items;
    }

    public ResourceHandler<ItemResource> automationHandler() {
        return automation;
    }

    public int comparatorSignal() {
        return ResourceHandlerUtil.getRedstoneSignalFromResourceHandler(items);
    }

    @Override
    protected void saveAdditional(ValueOutput tag) {
        super.saveAdditional(tag);
        items.serialize(tag.child("Items"));
    }

    @Override
    protected void loadAdditional(ValueInput tag) {
        super.loadAdditional(tag);
        tag.child("Items").ifPresent(items::deserialize);
    }

    /** 26.1.2 (was AssayAnvilBlock.onRemove): drop the contents when the block goes. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        if (level != null)
            for (int i = 0; i < items.size(); i++)
                net.minecraft.world.Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.stack(i));
    }

    // Client sync so the renderer can show the items on top.
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.hallmarked.assay_anvil");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new AssayAnvilMenu(id, inv, this);
    }
}
