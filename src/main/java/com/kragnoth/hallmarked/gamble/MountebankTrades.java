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

/** Mountebank trades. Offers are picked from the parcel data when a villager levels up, so datapacks control them. */
public final class MountebankTrades {
    private MountebankTrades() {}

    private interface Listing {
        MerchantOffer make(RandomSource random);
    }

    /**
     * The offers a Mountebank gains on reaching {@code level}. 26.1.2 dropped VillagerTradesEvent (trades are data:
     * villager_trade / trade_set), so VillagerTradesMixin calls this from Villager.updateTrades; the parcel JSON stays
     * the one place to edit. Same rules as before: each level lists a normal parcel and a slot reserved for an
     * "always" parcel (falling back to a normal one), level 1 also the scrap buy, and the villager takes two of its
     * level's listings at random, as vanilla did with item listings.
     */
    public static List<MerchantOffer> offersFor(int level, RandomSource random) {
        List<Listing> listings = new ArrayList<>();
        listings.add(r -> parcelOffer(level, r, false));
        listings.add(r -> {
            MerchantOffer always = parcelOffer(level, r, true);
            return always != null ? always : parcelOffer(level, r, false);
        });
        // A fence buys scrap: the only thing he'll take off your hands.
        if (level == 1) listings.add(r -> new MerchantOffer(new ItemCost(HMRegistries.SMITHS_SCRAP.get(), 6),
                new ItemStack(Items.EMERALD), 12, 1, 0.05f));
        java.util.Collections.shuffle(listings, new java.util.Random(random.nextLong()));
        List<MerchantOffer> out = new ArrayList<>();
        for (Listing l : listings) {
            if (out.size() >= 2) break;
            MerchantOffer o = l.make(random);
            if (o != null) out.add(o);
        }
        return out;
    }

    private static MerchantOffer parcelOffer(int level, RandomSource random, boolean always) {
        List<Parcel> options = new ArrayList<>();
        int total = 0;
        for (Parcel p : Parcel.STORE.all()) {
            if (p.level() == level && p.weight() > 0 && p.always() == always) {
                options.add(p);
                total += p.weight();
            }
        }
        if (total <= 0) return null;
        int pick = random.nextInt(total);
        Parcel chosen = options.get(options.size() - 1);
        for (Parcel p : options) {
            pick -= p.weight();
            if (pick < 0) { chosen = p; break; }
        }
        int price = chosen.priceMin() + random.nextInt(chosen.priceMax() - chosen.priceMin() + 1);
        Optional<ItemCost> second = chosen.secondItem() == null ? Optional.empty()
                : Optional.of(new ItemCost(chosen.secondItem(), chosen.secondCount()));
        return new MerchantOffer(new ItemCost(chosen.currency(), price), second, parcelStack(chosen), chosen.maxUses(), chosen.xp(), 0.05f);
    }

    public static ItemStack parcelStack(Parcel parcel) {
        ItemStack stack = new ItemStack(HMRegistries.PARCEL_ITEM.get());
        stack.set(HMRegistries.PARCEL.get(), parcel.name());
        stack.set(net.minecraft.core.component.DataComponents.ITEM_NAME,
                Component.translatable(parcel.name()).withStyle(parcel.color()));
        return stack;
    }
}
