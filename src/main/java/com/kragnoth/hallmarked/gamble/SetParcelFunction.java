package com.kragnoth.hallmarked.gamble;

import com.kragnoth.hallmarked.registry.HMRegistries;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * {@code hallmarked:set_parcel}: turns the stack into a sealed parcel (Mountebank trades, but works in any loot table).
 * Picks one entry by weight; parcels are named like their data file ({@code hallmarked:sworn_parcel}) or by their
 * full name ({@code hallmarked.parcel.sworn_parcel}). An unknown parcel empties the stack, which makes a villager
 * trade drop the offer instead of selling an empty parcel.
 *
 * <pre>{@code
 * { "function": "hallmarked:set_parcel", "parcels": [ { "parcel": "hallmarked:bundle_of_arms", "weight": 10 },
 *                                                    { "parcel": "hallmarked:bundle_of_harness" } ] }
 * }</pre>
 */
public class SetParcelFunction extends LootItemConditionalFunction {
    public record Entry(String parcel, int weight) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("parcel").forGetter(Entry::parcel),
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("weight", 10).forGetter(Entry::weight)
        ).apply(i, Entry::new));
    }

    public static final MapCodec<SetParcelFunction> CODEC = RecordCodecBuilder.mapCodec(i -> commonFields(i)
            .and(ExtraCodecs.nonEmptyList(Entry.CODEC.listOf()).fieldOf("parcels").forGetter(f -> f.parcels))
            .apply(i, SetParcelFunction::new));

    private final List<Entry> parcels;

    private SetParcelFunction(List<LootItemCondition> predicates, List<Entry> parcels) {
        super(predicates);
        this.parcels = parcels;
    }

    @Override
    public MapCodec<SetParcelFunction> codec() {
        return CODEC;
    }

    @Override
    public ItemStack run(ItemStack stack, LootContext ctx) {
        int total = 0;
        for (Entry e : parcels) total += e.weight();
        if (total <= 0) return ItemStack.EMPTY;
        int pick = ctx.getRandom().nextInt(total);
        Entry chosen = parcels.getLast();
        for (Entry e : parcels) {
            pick -= e.weight();
            if (pick < 0) { chosen = e; break; }
        }
        Parcel parcel = Parcel.find(chosen.parcel());
        if (parcel == null) return ItemStack.EMPTY;
        ItemStack out = stack.is(HMRegistries.PARCEL_ITEM.get()) ? stack : new ItemStack(HMRegistries.PARCEL_ITEM.get(), stack.getCount());
        Parcel.mark(out, parcel);
        return out;
    }
}
