package com.kragnoth.hallmarked.gamble;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kragnoth.hallmarked.grade.DataStore;
import com.kragnoth.hallmarked.grade.Strict;
import com.kragnoth.hallmarked.quality.Category;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;

/**
 * A sealed lot a Mountebank sells ({@code data/<ns>/parcels/*.json}): what's inside. Server-only: the parcel item
 * carries its name.
 *
 * <pre>{@code
 * { "color": "gray",
 *   "categories": ["tool", "bow", "shield", "armor", "bauble"],
 *   "luck": -1.0, "quality_chance": 0.5, "curse_chance": 0.2, "exceptional_chance": 0.05, "set_chance": 0.0 }
 * }</pre>
 * {@code categories} narrows what can be inside (default: anything). Contents come from the
 * {@code hallmarked:gamble/pool} item tag and roll with the grades' {@code "gamble"} weights plus {@code luck}.
 * <p>
 * 26.1.2: how a parcel is <em>sold</em> (level, price, currency, second cost, uses, xp) is vanilla villager trade
 * data: {@code data/hallmarked/villager_trade/mountebank/*.json} giving a parcel through the
 * {@code hallmarked:set_parcel} loot function, collected per level by the {@code #hallmarked:mountebank/level_N}
 * villager-trade tags and the {@code hallmarked:mountebank/level_N} trade sets.
 */
public record Parcel(String name, ChatFormatting color, Set<Category> categories, double luck,
                     double qualityChance, double curseChance, double exceptionalChance, double setChance,
                     JsonObject source) {

    public static final DataStore<Parcel> STORE = new DataStore<>("parcels", Parcel::parse, Parcel::name, Parcel::source);

    /** Keys that moved to villager_trade data in 26.1.2; still accepted (ignored) so old packs load with one warning. */
    private static final Set<String> MOVED_TO_TRADES = Set.of("level", "weight", "price", "second_cost", "max_uses", "xp", "currency", "always");

    public static Parcel parse(Identifier id, JsonObject json) {
        Strict.warnUnknownKeys(id, json, Set.of("name", "color", "categories", "luck", "quality_chance", "curse_chance",
                "exceptional_chance", "set_chance", "level", "weight", "price", "second_cost", "max_uses", "xp", "currency", "always"), "Parcel");
        if (MOVED_TO_TRADES.stream().anyMatch(json::has))
            com.kragnoth.hallmarked.Hallmarked.LOG.warn("Parcel {}: level/price/currency/weight/always now live in villager_trade data "
                    + "(data/hallmarked/villager_trade/mountebank); those keys are ignored", id);
        String name = GsonHelper.getAsString(json, "name", id.getNamespace() + ".parcel." + id.getPath().replace('/', '.'));
        ChatFormatting color = ChatFormatting.getByName(GsonHelper.getAsString(json, "color", "gray"));
        if (color == null || !color.isColor()) color = ChatFormatting.GRAY;
        Set<Category> cats = EnumSet.noneOf(Category.class);
        for (JsonElement e : GsonHelper.getAsJsonArray(json, "categories", new JsonArray())) {
            cats.add(Category.valueOf(e.getAsString().toUpperCase(Locale.ROOT)));
        }
        if (cats.isEmpty()) cats = EnumSet.of(Category.TOOL, Category.BOW, Category.SHIELD, Category.ARMOR, Category.BAUBLE);
        JsonObject source = json.deepCopy();
        source.addProperty("name", name);
        return new Parcel(name, color, Set.copyOf(cats),
                GsonHelper.getAsDouble(json, "luck", 0), p(json, "quality_chance", 0.5), p(json, "curse_chance", 0.2),
                p(json, "exceptional_chance", 0.05), p(json, "set_chance", 0), source);
    }

    /** By full name ({@code hallmarked.parcel.sworn_parcel}) or file id ({@code hallmarked:sworn_parcel}). */
    public static @Nullable Parcel find(String ref) {
        Parcel p = STORE.get(ref);
        if (p != null) return p;
        Identifier id = Identifier.tryParse(ref);
        return id == null ? null : STORE.get(id.getNamespace() + ".parcel." + id.getPath().replace('/', '.'));
    }

    /** Makes {@code stack} (a parcel item) this parcel: the parcel component plus its coloured name. */
    public static void mark(net.minecraft.world.item.ItemStack stack, Parcel parcel) {
        stack.set(com.kragnoth.hallmarked.registry.HMRegistries.PARCEL.get(), parcel.name());
        stack.set(net.minecraft.core.component.DataComponents.ITEM_NAME,
                net.minecraft.network.chat.Component.translatable(parcel.name()).withStyle(parcel.color()));
    }

    private static double p(JsonObject json, String key, double def) {
        return Math.max(0, Math.min(1, GsonHelper.getAsDouble(json, key, def)));
    }
}
