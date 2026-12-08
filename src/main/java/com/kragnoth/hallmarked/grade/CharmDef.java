package com.kragnoth.hallmarked.grade;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

/**
 * A charm: Asheron's Call's minor/major cantrips. A lesser charm adds +1 (a greater charm +2) virtual levels of one
 * enchantment to the piece it rolled on - added to whatever the item really has, never written to it, dormant while
 * the piece is Unappraised. Charms only roll onto items the enchantment supports ({@code Enchantment#canEnchant}).
 *
 * <pre>{@code
 * { "name": "hallmarked.charm.unbreaking", "enchantment": "minecraft:unbreaking", "weight": 10,
 *   "for": ["weapon", "#minecraft:pickaxes"], "lesser": 1, "greater": 2 }
 * }</pre>
 * {@code for} narrows tools exactly like an affix's; {@code lesser}/{@code greater} are the levels each grants.
 */
public record CharmDef(String name, ResourceLocation enchantment, int weight, List<String> forTools,
                       int lesserLevel, int greaterLevel, JsonObject source) {

    public int levelFor(int tier) {
        return tier >= 2 ? greaterLevel : lesserLevel;
    }

    /** Same "for" rules as {@link Affix#fits}: only tools are narrowed. */
    public boolean fits(net.minecraft.world.item.ItemStack stack) {
        if (forTools.isEmpty()) return true;
        Affix probe = new Affix(name, Affix.Type.PREFIX, weight, name, java.util.Map.of(), List.of(), forTools, source);
        return probe.fits(stack);
    }

    public static CharmDef parse(ResourceLocation id, JsonObject json) {
        String name = GsonHelper.getAsString(json, "name", id.getNamespace() + ".charm." + id.getPath().replace('/', '.'));
        Strict.warnUnknownKeys(id, json, java.util.Set.of("name", "enchantment", "weight", "for", "lesser", "greater",
                "requires_mods", "enabled"), "Charm");
        ResourceLocation ench = ResourceLocation.parse(GsonHelper.getAsString(json, "enchantment").toLowerCase(Locale.ROOT));
        List<String> forTools = new ArrayList<>();
        if (json.has("for")) {
            JsonElement f = json.get("for");
            if (f.isJsonArray()) for (JsonElement e : f.getAsJsonArray()) forTools.add(e.getAsString().toLowerCase(Locale.ROOT));
            else forTools.add(f.getAsString().toLowerCase(Locale.ROOT));
        }
        JsonObject source = json.deepCopy();
        source.addProperty("name", name);
        return new CharmDef(name, ench, Math.min(1_000_000, Math.max(0, GsonHelper.getAsInt(json, "weight", 10))), List.copyOf(forTools),
                Math.max(1, Math.min(10, GsonHelper.getAsInt(json, "lesser", 1))),
                Math.max(1, Math.min(10, GsonHelper.getAsInt(json, "greater", 2))), source);
    }
}
