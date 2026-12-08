package com.kragnoth.hallmarked.grade;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kragnoth.hallmarked.quality.Category;
import com.kragnoth.hallmarked.quality.Sectioned;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * A wielder cantrip (data: {@code cantrips/*.json}): Asheron's Call's Minor / Major / Epic / Legendary cantrips. While the
 * piece is held (tools in the main hand, bows in either, shields in the off hand), worn (armor in its slot) or slotted
 * (baubles), it buffs the PLAYER by one attribute. Within a {@code group} only the strongest cantrip the player carries
 * counts - two Epic Vitality pieces give Epic Vitality once - so stacking cantrips across gear means variety, not piles.
 *
 * <pre>{@code
 * { "name": "hallmarked.cantrip.vitality", "group": "vitality", "attribute": "minecraft:generic.max_health",
 *   "operation": "addition", "values": [1, 2, 3, 5], "on": ["armor", "shield", "bauble"], "weight": 10 }
 * }</pre>
 * {@code values} are Minor, Major, Epic, Legendary. {@code on} lists categories (tool, bow, shield, armor, helmet,
 * chestplate, leggings, boots, bauble); {@code for} narrows tools like an affix's.
 */
public record CantripDef(String name, String group, ResourceLocation attributeId, AttributeModifier.Operation operation,
                         double[] values, Set<Category> on, List<String> forTools, int weight, JsonObject source)
        implements Sectioned {

    @Override
    public boolean has(Category c) {
        return on.contains(c);
    }

    public double value(int tier) {
        return values[Math.max(1, Math.min(4, tier)) - 1];
    }

    public Optional<Holder.Reference<Attribute>> attribute() {
        return BuiltInRegistries.ATTRIBUTE.getHolder(attributeId);
    }

    public boolean fits(net.minecraft.world.item.ItemStack stack) {
        if (forTools.isEmpty()) return true;
        return new Affix(name, Affix.Type.PREFIX, weight, name, java.util.Map.of(), List.of(), forTools, source).fits(stack);
    }

    public static CantripDef parse(ResourceLocation id, JsonObject json) {
        String name = GsonHelper.getAsString(json, "name", id.getNamespace() + ".cantrip." + id.getPath().replace('/', '.'));
        Strict.warnUnknownKeys(id, json, Set.of("name", "group", "attribute", "operation", "values", "on", "for", "weight",
                "requires_mods", "enabled"), "Cantrip");
        JsonArray vals = GsonHelper.getAsJsonArray(json, "values");
        if (vals.size() != 4) throw new IllegalArgumentException("\"values\" needs 4 entries: minor, major, epic, legendary");
        double[] values = new double[4];
        for (int i = 0; i < 4; i++) values[i] = vals.get(i).getAsDouble();
        Set<Category> on = EnumSet.noneOf(Category.class);
        for (JsonElement e : GsonHelper.getAsJsonArray(json, "on")) {
            String k = e.getAsString().toLowerCase(Locale.ROOT);
            Category c = null;
            for (Category x : Category.values()) if (x.key().equals(k)) c = x;
            if (c == null) throw new IllegalArgumentException("unknown category '" + k + "' in \"on\"");
            on.add(c);
        }
        List<String> forTools = new ArrayList<>();
        if (json.has("for")) {
            JsonElement f = json.get("for");
            if (f.isJsonArray()) for (JsonElement e : f.getAsJsonArray()) forTools.add(e.getAsString().toLowerCase(Locale.ROOT));
            else forTools.add(f.getAsString().toLowerCase(Locale.ROOT));
        }
        ResourceLocation attr = ResourceLocation.parse(GsonHelper.getAsString(json, "attribute").toLowerCase(Locale.ROOT));
        if (BuiltInRegistries.ATTRIBUTE.getHolder(attr).isEmpty()) throw new IllegalArgumentException("unknown attribute " + attr);
        JsonObject source = json.deepCopy();
        source.addProperty("name", name);
        return new CantripDef(name, GsonHelper.getAsString(json, "group", name), attr,
                Strict.operation(GsonHelper.getAsString(json, "operation", "addition")), values, on, List.copyOf(forTools),
                Math.max(0, GsonHelper.getAsInt(json, "weight", 10)), source);
    }
}
