package com.kragnoth.hallmarked.grade;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kragnoth.hallmarked.quality.Category;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * A cosmetic material (data: {@code materials/*.json}): a word in the item's name and nothing else - "Teak Bow",
 * "Wrought Iron Sword", "Drowned Iron Sword" - Asheron's Call style, so two pieces of the same base read as different
 * finds. No stats, no salvage effect.
 *
 * <pre>{@code
 * { "name": "hallmarked.material.teak", "items": ["minecraft:bow", "#c:tools/bow"], "weight": 10 }
 * { "name": "hallmarked.material.wrought", "tool_tiers": ["iron"], "armor_materials": ["minecraft:iron"] }
 * { "name": "hallmarked.material.drowned", "tables": ["minecraft:chests/shipwreck_*"], "priority": 10, "chance": 0.7 }
 * }</pre>
 * Base matching ({@code items} ids/#tags, {@code tool_tiers}, {@code armor_materials}, {@code categories}) works like an
 * item tier; with none of them the material fits any equipment. Provenance conditions ({@code tables} loot-table ids with
 * a trailing {@code *} prefix match, {@code dimensions}) must ALL hold when present - such materials are what a piece is
 * called because of where it was found. Among the materials that fit, only those of the highest {@code priority} are
 * considered (each rolls its {@code chance} first, else the next priority down), then one is picked by {@code weight}.
 */
public record MaterialDef(String name, List<String> items, Set<String> toolTiers, Set<ResourceLocation> armorMaterials,
                          Set<String> categories, List<String> tables, Set<ResourceLocation> dimensions, int priority,
                          double chance, int weight, JsonObject source) {

    public boolean fitsBase(ItemStack stack) {
        if (items.isEmpty() && toolTiers.isEmpty() && armorMaterials.isEmpty() && categories.isEmpty()) return true;
        for (String s : items) {
            if (s.startsWith("#") ? stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(s.substring(1))))
                    : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(s)) return true;
        }
        if (!toolTiers.isEmpty() && stack.getItem() instanceof TieredItem t && t.getTier() instanceof Tiers vanilla
                && toolTiers.contains(vanilla.name().toLowerCase(Locale.ROOT))) return true;
        if (!armorMaterials.isEmpty() && stack.getItem() instanceof ArmorItem a) {
            var key = a.getMaterial().unwrapKey();
            if (key.isPresent() && armorMaterials.contains(key.get().location())) return true;
        }
        if (!categories.isEmpty()) {
            Category c = com.kragnoth.hallmarked.quality.Equipment.categoryOf(stack);
            if (c != null && categories.contains(c.key())) return true;
        }
        return false;
    }

    public boolean fitsPlace(@Nullable ResourceLocation table, @Nullable Level level) {
        if (!tables.isEmpty()) {
            if (table == null) return false;
            String id = table.toString();
            boolean any = false;
            for (String t : tables) if (t.endsWith("*") ? id.startsWith(t.substring(0, t.length() - 1)) : id.equals(t)) { any = true; break; }
            if (!any) return false;
        }
        if (!dimensions.isEmpty() && (level == null || !dimensions.contains(level.dimension().location()))) return false;
        return true;
    }

    public static MaterialDef parse(ResourceLocation id, JsonObject json) {
        String name = GsonHelper.getAsString(json, "name", id.getNamespace() + ".material." + id.getPath().replace('/', '.'));
        Strict.warnUnknownKeys(id, json, Set.of("name", "items", "tool_tiers", "armor_materials", "categories", "tables",
                "dimensions", "priority", "chance", "weight", "requires_mods", "enabled"), "Material");
        List<String> items = new ArrayList<>(), tables = new ArrayList<>();
        Set<String> tiers = new java.util.HashSet<>(), cats = new java.util.HashSet<>();
        Set<ResourceLocation> armor = new java.util.HashSet<>(), dims = new java.util.HashSet<>();
        for (JsonElement e : GsonHelper.getAsJsonArray(json, "items", new com.google.gson.JsonArray())) items.add(e.getAsString());
        for (JsonElement e : GsonHelper.getAsJsonArray(json, "tool_tiers", new com.google.gson.JsonArray())) tiers.add(e.getAsString().toLowerCase(Locale.ROOT));
        for (JsonElement e : GsonHelper.getAsJsonArray(json, "armor_materials", new com.google.gson.JsonArray())) armor.add(ResourceLocation.parse(e.getAsString()));
        for (JsonElement e : GsonHelper.getAsJsonArray(json, "categories", new com.google.gson.JsonArray())) cats.add(e.getAsString().toLowerCase(Locale.ROOT));
        for (JsonElement e : GsonHelper.getAsJsonArray(json, "tables", new com.google.gson.JsonArray())) tables.add(e.getAsString());
        for (JsonElement e : GsonHelper.getAsJsonArray(json, "dimensions", new com.google.gson.JsonArray())) dims.add(ResourceLocation.parse(e.getAsString()));
        JsonObject source = json.deepCopy();
        source.addProperty("name", name);
        return new MaterialDef(name, List.copyOf(items), Set.copyOf(tiers), Set.copyOf(armor), Set.copyOf(cats), List.copyOf(tables),
                Set.copyOf(dims), GsonHelper.getAsInt(json, "priority", 0),
                Math.max(0, Math.min(1, GsonHelper.getAsDouble(json, "chance", 1.0))), Math.max(0, GsonHelper.getAsInt(json, "weight", 10)), source);
    }
}
