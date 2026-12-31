package com.kragnoth.hallmarked.gamble;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kragnoth.hallmarked.Hallmarked;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.trading.VillagerTrade;

/**
 * How the Mountebank sells a parcel, read from the villager_trade data for the JEI pages (that data stays on the
 * server). {@code max} is 0 when the price comes from a number provider that can't be put into words.
 */
public record ParcelSale(String parcel, int level, Item item, int min, int max, Optional<Item> second, int secondCount) {
    public static final Codec<ParcelSale> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("parcel").forGetter(ParcelSale::parcel),
            Codec.INT.fieldOf("level").forGetter(ParcelSale::level),
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(ParcelSale::item),
            Codec.INT.fieldOf("min").forGetter(ParcelSale::min),
            Codec.INT.fieldOf("max").forGetter(ParcelSale::max),
            BuiltInRegistries.ITEM.byNameCodec().optionalFieldOf("second").forGetter(ParcelSale::second),
            Codec.INT.optionalFieldOf("second_count", 1).forGetter(ParcelSale::secondCount)
    ).apply(i, ParcelSale::new));

    /** What the client was last told; in singleplayer, what the server last read. */
    public static volatile List<ParcelSale> known = List.of();

    /** Every parcel the trade sets {@code hallmarked:mountebank/level_1..5} can offer. */
    public static List<ParcelSale> read(MinecraftServer server) {
        List<ParcelSale> out = new ArrayList<>();
        var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        var sets = server.registryAccess().lookupOrThrow(Registries.TRADE_SET);
        for (int level = 1; level <= 5; level++) {
            var set = sets.getValue(Hallmarked.id("mountebank/level_" + level));
            if (set == null) continue;
            for (var trade : set.getTrades()) {
                try {
                    var json = VillagerTrade.CODEC.encodeStart(ops, trade.value()).result();
                    if (json.isPresent()) read(json.get().getAsJsonObject(), level, out);
                } catch (RuntimeException e) {
                    Hallmarked.LOG.warn("Can't describe Mountebank trade {}: {}", trade.getRegisteredName(), e.toString());
                }
            }
        }
        return List.copyOf(out);
    }

    private static void read(JsonObject trade, int level, List<ParcelSale> out) {
        if (!trade.has("given_item_modifiers")) return;
        JsonObject wants = trade.getAsJsonObject("wants");
        int[] price = count(wants.get("count"));
        JsonObject more = trade.has("additional_wants") ? trade.getAsJsonObject("additional_wants") : null;
        for (JsonElement m : trade.getAsJsonArray("given_item_modifiers")) {
            JsonObject f = m.getAsJsonObject();
            if (!f.has("function") || !f.get("function").getAsString().equals("hallmarked:set_parcel")) continue;
            for (JsonElement e : f.getAsJsonArray("parcels")) {
                JsonObject entry = e.getAsJsonObject();
                Parcel parcel = Parcel.find(entry.get("parcel").getAsString());
                if (parcel == null || (entry.has("weight") && entry.get("weight").getAsInt() <= 0)) continue;
                out.add(new ParcelSale(parcel.name(), level, item(wants), price[0], price[1],
                        Optional.ofNullable(more).map(ParcelSale::item), more == null ? 1 : Math.max(1, count(more.get("count"))[0])));
            }
        }
    }

    private static Item item(JsonObject cost) {
        return BuiltInRegistries.ITEM.getValue(Identifier.parse(cost.get("id").getAsString()));
    }

    /** A number provider as {lowest, highest}: a constant or a uniform range of constants, otherwise {1, 0}. */
    private static int[] count(JsonElement e) {
        if (e == null) return new int[] {1, 1};
        if (e.isJsonPrimitive()) return new int[] {Math.round(e.getAsFloat()), Math.round(e.getAsFloat())};
        JsonObject o = e.getAsJsonObject();
        if (o.has("value") && o.get("value").isJsonPrimitive()) return count(o.get("value"));
        if (o.has("min") && o.has("max") && o.get("min").isJsonPrimitive() && o.get("max").isJsonPrimitive()) {
            return new int[] {count(o.get("min"))[0], count(o.get("max"))[0]};
        }
        return new int[] {1, 0};
    }
}
