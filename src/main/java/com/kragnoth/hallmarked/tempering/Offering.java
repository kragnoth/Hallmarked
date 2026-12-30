package com.kragnoth.hallmarked.tempering;

import com.google.gson.JsonObject;
import com.kragnoth.hallmarked.grade.Strict;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Something the Ashen Altar accepts from the off hand ({@code data/<ns>/offerings/*.json}), and the odds it buys.
 *
 * <pre>{@code { "item": "minecraft:echo_shard", "count": 1,
 *   "odds": { "ascend": 40, "forbidden": 25, "flaw": 20, "nothing": 15 } } }</pre>
 * {@code item} is an item id or a {@code #tag}. {@code odds} are relative weights per effect; an effect left out can't
 * happen. Without {@code odds} the weights in {@code data/<ns>/tempering/*.json} apply.
 */
public record Offering(String name, String item, int count, Map<TemperOutcome.Effect, Double> odds, JsonObject source) {

    public static Offering parse(ResourceLocation id, JsonObject json) {
        Strict.warnUnknownKeys(id, json, Set.of("name", "item", "count", "odds", "enabled", "requires_mods"), "Offering");
        String name = GsonHelper.getAsString(json, "name", id.toString());
        String item = GsonHelper.getAsString(json, "item").toLowerCase(Locale.ROOT);
        if (item.startsWith("#")) {
            ResourceLocation.parse(item.substring(1)); // throws if malformed
        } else if (BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(item)).isEmpty()) {
            throw new IllegalArgumentException("unknown item '" + item + "'");
        }
        int count = GsonHelper.getAsInt(json, "count", 1);
        if (count < 1 || count > 64) throw new IllegalArgumentException("count must be 1 to 64");

        Map<TemperOutcome.Effect, Double> odds = new EnumMap<>(TemperOutcome.Effect.class);
        if (json.has("odds")) {
            double total = 0;
            for (var e : GsonHelper.getAsJsonObject(json, "odds").entrySet()) {
                double w = GsonHelper.convertToDouble(e.getValue(), e.getKey());
                if (!Double.isFinite(w) || w < 0) throw new IllegalArgumentException("odds can't be negative");
                odds.put(TemperOutcome.parseEffect(e.getKey()), w);
                total += w;
            }
            if (total <= 0) throw new IllegalArgumentException("odds need at least one value above 0");
        }
        JsonObject source = json.deepCopy();
        source.addProperty("name", name);
        return new Offering(name, item, count, java.util.Collections.unmodifiableMap(odds), source);
    }

    /** The right item, whatever the count. */
    public boolean matches(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (item.startsWith("#")) return stack.is(tag());
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(item);
    }

    private TagKey<Item> tag() {
        return TagKey.create(Registries.ITEM, ResourceLocation.parse(item.substring(1)));
    }

    /** Every item this accepts, at the count it costs. */
    public List<ItemStack> stacks() {
        List<ItemStack> out = new ArrayList<>();
        if (item.startsWith("#")) {
            for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag())) out.add(new ItemStack(holder.value(), count));
        } else {
            BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(item)).ifPresent(i -> out.add(new ItemStack(i, count)));
        }
        return out;
    }

    /** "4x Blaze Powder"; a tag lists its first few items. */
    public MutableComponent label() {
        List<ItemStack> stacks = stacks();
        MutableComponent items = Component.empty();
        for (int i = 0; i < Math.min(3, stacks.size()); i++) {
            if (i > 0) items.append(" / ");
            items.append(stacks.get(i).getHoverName());
        }
        if (stacks.size() > 3) items.append(" / ...");
        if (stacks.isEmpty()) items.append(item);
        return Component.translatable("hallmarked.offering.label", count, items);
    }
}
