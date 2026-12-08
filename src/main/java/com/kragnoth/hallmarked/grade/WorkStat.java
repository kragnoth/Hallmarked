package com.kragnoth.hallmarked.grade;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kragnoth.hallmarked.quality.Category;
import com.kragnoth.hallmarked.quality.Sectioned;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * A workmanship stat (data: {@code workmanship/*.json}): one property of the piece as it was made, rolled min..max inside
 * the grade's band. Asheron's Call "mutation".
 *
 * <pre>{@code
 * { "name": "hallmarked.work.edge", "for": "weapon",
 *   "tool": { "modifiers": [ { "name": "edge", "attribute": "minecraft:generic.attack_damage",
 *                              "operation": "base", "min": 0.8, "max": 1.3 } ] } }
 * }</pre>
 *
 * <p>{@code "operation": "base"} rescales the item's OWN default modifier for that attribute (the one its item
 * definition gives it: vanilla's base_attack_damage / base_attack_speed / armor.*, or a modded item's own), so the
 * rolled number becomes the item's base stat - the green "7.2 Attack Damage" line - and enchantments, affixes, qualities,
 * inlays and charms all stack on top of it. The factor applies to the attribute's total from that item (including the
 * attribute's default value, e.g. the player's 1 attack damage), so x1.3 on an iron sword is 6 -> 7.8. Works for any
 * modded weapon or armor, relative to its own base. An item with no such default modifier is unaffected by that line.
 * The other operations ({@code addition}, {@code multiply_base}, {@code multiply_total}) add a modifier as affixes do.
 */
public record WorkStat(String name, int weight, List<String> forTools, Map<Category, List<Mod>> sections, JsonObject source)
        implements Sectioned {

    /** @param base true for "operation": "base" (scale the item's own modifier); otherwise {@code operation} is used */
    public record Mod(String name, ResourceLocation attributeId, boolean base, AttributeModifier.Operation operation,
                      double min, double max) {
        public double value(float roll) {
            return min + (max - min) * roll;
        }

        public Optional<Holder.Reference<Attribute>> attribute() {
            return BuiltInRegistries.ATTRIBUTE.getHolder(attributeId);
        }
    }

    @Override
    public boolean has(Category c) {
        return sections.containsKey(c);
    }

    public List<Mod> section(Category c) {
        return sections.getOrDefault(c, List.of());
    }

    public boolean fits(net.minecraft.world.item.ItemStack stack) {
        if (forTools.isEmpty()) return true;
        return new Affix(name, Affix.Type.PREFIX, weight, name, Map.of(), List.of(), forTools, source).fits(stack);
    }

    public static WorkStat parse(ResourceLocation id, JsonObject json) {
        String name = GsonHelper.getAsString(json, "name", id.getNamespace() + ".work." + id.getPath().replace('/', '.'));
        Strict.warnUnknownKeys(id, json, Strict.withSections("name", "weight", "for", "requires_mods"), "Workmanship stat");
        Map<Category, List<Mod>> sections = new EnumMap<>(Category.class);
        for (Category c : Category.values()) {
            if (!json.has(c.key())) continue;
            JsonArray arr = GsonHelper.getAsJsonArray(GsonHelper.getAsJsonObject(json, c.key()), "modifiers", new JsonArray());
            List<Mod> mods = new ArrayList<>();
            for (JsonElement e : arr) {
                JsonObject m = e.getAsJsonObject();
                Strict.warnUnknownKeys(id, m, Strict.MODIFIER_KEYS, "Workmanship modifier in");
                String op = GsonHelper.getAsString(m, "operation", "multiply_total").toLowerCase(Locale.ROOT);
                boolean base = op.equals("base");
                double min = GsonHelper.getAsDouble(m, "min"), max = GsonHelper.getAsDouble(m, "max");
                if (base && (min <= 0 || max <= 0)) throw new IllegalArgumentException("\"base\" factors must be > 0");
                String modName = GsonHelper.getAsString(m, "name").toLowerCase(Locale.ROOT);
                if (!ResourceLocation.isValidPath(modName)) throw new IllegalArgumentException("invalid modifier name '" + modName + "'");
                Mod mod = new Mod(modName, ResourceLocation.parse(GsonHelper.getAsString(m, "attribute").toLowerCase(Locale.ROOT)),
                        base, base ? AttributeModifier.Operation.ADD_VALUE : Strict.operation(op), min, max);
                if (mod.attribute().isEmpty()) throw new IllegalArgumentException("unknown attribute " + mod.attributeId());
                mods.add(mod);
            }
            sections.put(c, List.copyOf(mods));
        }
        List<String> forTools = new ArrayList<>();
        if (json.has("for")) {
            JsonElement f = json.get("for");
            if (f.isJsonArray()) for (JsonElement e : f.getAsJsonArray()) forTools.add(e.getAsString().toLowerCase(Locale.ROOT));
            else forTools.add(f.getAsString().toLowerCase(Locale.ROOT));
        }
        JsonObject source = json.deepCopy();
        source.addProperty("name", name);
        return new WorkStat(name, Math.max(0, GsonHelper.getAsInt(json, "weight", 1)), List.copyOf(forTools), sections, source);
    }
}
