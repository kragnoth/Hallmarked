package com.kragnoth.hallmarked.tempering;

import com.kragnoth.hallmarked.registry.HMRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Stores nothing: it only gives the client something to draw the offerings on the cloth with. */
public class AshenAltarBlockEntity extends BlockEntity {
    public AshenAltarBlockEntity(BlockPos pos, BlockState state) {
        super(HMRegistries.ASHEN_ALTAR_BE.get(), pos, state);
    }
}
