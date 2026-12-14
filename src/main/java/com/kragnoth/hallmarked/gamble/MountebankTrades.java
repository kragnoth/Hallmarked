package com.kragnoth.hallmarked.gamble;

import com.kragnoth.hallmarked.registry.HMRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;

/** Mountebank helpers. The offers themselves are villager_trade / trade_set data (see {@link Parcel}). */
public final class MountebankTrades {
    private MountebankTrades() {}

    public static ItemStack parcelStack(Parcel parcel) {
        ItemStack stack = new ItemStack(HMRegistries.PARCEL_ITEM.get());
        Parcel.mark(stack, parcel);
        return stack;
    }
}
