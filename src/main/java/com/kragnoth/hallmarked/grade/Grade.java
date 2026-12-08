package com.kragnoth.hallmarked.grade;

import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

/**
 * A grade of work: how many affixes an item carries and how strongly they roll.
 *
 * <pre>{@code
 * { "name": "hallmarked.grade.masterwork", "color": "yellow", "rank": 3,
 *   "affixes": { "min": 3, "max": 4 }, "max_prefixes": 2, "max_suffixes": 2, "flaws": 0,
 *   "roll": { "min": 0.25, "max": 0.85 }, "titled": true, "hidden": false,
 *   "luck_scaling": 2.0, "weights": { "crafted": 7.5, "loot": 19 },
 *   "workmanship": { "min": 0.5, "max": 0.95 }, "charms": { "lesser": 0.3, "greater": 0.05, "max": 1 } }
 * }</pre>
 *
 * @param rank        display/sort order (higher is better)
 * @param titled      gets a generated two-word title instead of a prefix/suffix name
 * @param hidden      no grade line in the tooltip (used for Common)
 * @param luckScaling how strongly Luck pushes this grade's weight up (negative pushes it down)
 * @param weights     base weight per roll source ("crafted", "loot", or any source a loot modifier names)
 * @param inlaySlots  how many inlays this grade of work accepts at the smithing table
 * @param inlayTint   if set, an inlaid item of this grade shows its (otherwise plain) name in this colour
 * @param beam        dropped items of this grade, and mobs carrying it, show a light pillar in the grade colour (client)
 * @param champion    mobs carrying this grade get a title over their head: "Zombie, Bearer of Grim Ledger" (client)
 * @param salvage     Smith's Scrap a grindstone gives for an unenchanted, un-inlaid piece of this grade
 * @param appraise    found (non-crafted) items of this grade arrive Unappraised: affixes hidden and inactive until
 *                    struck at an Assay Anvil
 * @param sell        emeralds a Mountebank's Coffer pays for a piece of this grade (0: he won't buy it)
 * @param durability  max-durability multiplier for items of this grade (Shoddy wears out sooner, fine work lasts)
 * @param workMin     low end of the band this grade's workmanship rolls land in (0..1 within each stat's range)
 * @param workMax     high end of that band; Asheron's Call style, better work mutates the base stats further up
 * @param charmLesser chance per charm slot of a lesser charm (+1 virtual enchantment level)
 * @param charmGreater chance per charm slot of a greater charm (+2), checked first
 * @param charmMax    charm slots: how many charms this grade can carry
 * @param cantripSlots   how many wielder cantrips this grade can carry
 * @param cantripChance  per slot, chance of a Minor, Major, Epic, Legendary cantrip (checked Legendary first)
 * @param cantripMinLuck per tier, the luck a roll needs before that tier can appear (Epic/Legendary: hoards and vaults)
 */
public record Grade(String name, ChatFormatting color, int rank, int minAffixes, int maxAffixes,
                    int maxPrefixes, int maxSuffixes, int flaws, float rollMin, float rollMax,
                    boolean titled, boolean hidden, double luckScaling, Map<String, Double> weights,
                    int inlaySlots, @org.jetbrains.annotations.Nullable net.minecraft.network.chat.TextColor inlayTint,
                    @org.jetbrains.annotations.Nullable Announce announce, boolean beam, boolean champion,
                    int salvage, boolean appraise, double durability, int sell,
                    float workMin, float workMax, double charmLesser, double charmGreater, int charmMax,
                    int cantripSlots, double[] cantripChance, double[] cantripMinLuck, JsonObject source) {

    /**
     * Fanfare when a player's roll lands on this grade: {@code {"sound": "...", "pitch": 1.4, "scope": "player"|"server"}}.
     * "player" plays the sound and an action-bar line for the finder; "server" also tells everyone in chat.
     */
    public record Announce(ResourceLocation sound, float pitch, boolean serverWide) {}

    /** Weight for a roll source. Custom sources a grade doesn't list fall back to "loot", then "crafted". */
    public double weight(String source) {
        Double w = weights.get(source);
        if (w == null) w = weights.get("loot");
        if (w == null) w = weights.get("crafted");
        return w == null ? 0.0 : w;
    }

    public static Grade parse(ResourceLocation id, JsonObject json) {
        String name = GsonHelper.getAsString(json, "name", id.getNamespace() + ".grade." + id.getPath());
        Strict.warnUnknownKeys(id, json, java.util.Set.of("name", "color", "rank", "affixes", "max_prefixes", "max_suffixes",
                "flaws", "roll", "titled", "hidden", "luck_scaling", "weights", "inlay_slots", "inlay_tint", "announce", "beam", "champion", "salvage", "appraise", "durability", "sell", "workmanship", "charms", "cantrips", "enabled"), "Grade");
        ChatFormatting color = Strict.color(GsonHelper.getAsString(json, "color", "white"));
        JsonObject affixes = GsonHelper.getAsJsonObject(json, "affixes", new JsonObject());
        JsonObject roll = GsonHelper.getAsJsonObject(json, "roll", new JsonObject());
        JsonObject w = GsonHelper.getAsJsonObject(json, "weights", new JsonObject());
        JsonObject work = GsonHelper.getAsJsonObject(json, "workmanship", new JsonObject());
        JsonObject charms = GsonHelper.getAsJsonObject(json, "charms", new JsonObject());
        JsonObject cantrips = GsonHelper.getAsJsonObject(json, "cantrips", new JsonObject());
        Map<String, Double> weights = new HashMap<>();
        for (var e : w.entrySet()) weights.put(e.getKey(), Math.min(1.0e6, Math.max(0.0, e.getValue().getAsDouble())));

        JsonObject source = json.deepCopy();
        source.addProperty("name", name);
        return new Grade(name, color == null ? ChatFormatting.WHITE : color,
                GsonHelper.getAsInt(json, "rank", 0),
                GsonHelper.getAsInt(affixes, "min", 0), GsonHelper.getAsInt(affixes, "max", 0),
                GsonHelper.getAsInt(json, "max_prefixes", 3), GsonHelper.getAsInt(json, "max_suffixes", 3),
                GsonHelper.getAsInt(json, "flaws", 0),
                GsonHelper.getAsFloat(roll, "min", 0f), GsonHelper.getAsFloat(roll, "max", 1f),
                GsonHelper.getAsBoolean(json, "titled", false), GsonHelper.getAsBoolean(json, "hidden", false),
                GsonHelper.getAsDouble(json, "luck_scaling", 0.0), Map.copyOf(weights),
                Math.max(0, GsonHelper.getAsInt(json, "inlay_slots", 0)),
                json.has("inlay_tint") ? net.minecraft.network.chat.TextColor.parseColor(GsonHelper.getAsString(json, "inlay_tint"))
                        .getOrThrow(msg -> new IllegalArgumentException("bad inlay_tint: " + msg)) : null,
                parseAnnounce(json), GsonHelper.getAsBoolean(json, "beam", false), GsonHelper.getAsBoolean(json, "champion", false),
                Math.max(0, GsonHelper.getAsInt(json, "salvage", 0)), GsonHelper.getAsBoolean(json, "appraise", false),
                Math.max(0.05, Math.min(20.0, GsonHelper.getAsDouble(json, "durability", 1.0))),
                Math.max(0, Math.min(64, GsonHelper.getAsInt(json, "sell", 0))),
                clamp01(GsonHelper.getAsFloat(work, "min", 0.2f)), clamp01(GsonHelper.getAsFloat(work, "max", 0.8f)),
                clamp01(GsonHelper.getAsDouble(charms, "lesser", 0.0)), clamp01(GsonHelper.getAsDouble(charms, "greater", 0.0)),
                Math.max(0, Math.min(4, GsonHelper.getAsInt(charms, "max", 1))),
                Math.max(0, Math.min(4, GsonHelper.getAsInt(cantrips, "slots", 0))), tierChances(cantrips), tierMinLuck(cantrips), source);
    }

    private static final String[] TIERS = {"minor", "major", "epic", "legendary"};

    private static double[] tierChances(JsonObject c) {
        double[] out = new double[4];
        for (int i = 0; i < 4; i++) out[i] = clamp01(GsonHelper.getAsDouble(c, TIERS[i], 0.0));
        return out;
    }

    private static double[] tierMinLuck(JsonObject c) {
        JsonObject m = GsonHelper.getAsJsonObject(c, "min_luck", new JsonObject());
        double[] out = new double[4];
        for (int i = 0; i < 4; i++) out[i] = GsonHelper.getAsDouble(m, TIERS[i], -1000.0);
        return out;
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    @org.jetbrains.annotations.Nullable
    private static Announce parseAnnounce(JsonObject json) {
        if (!json.has("announce")) return null;
        JsonObject a = GsonHelper.getAsJsonObject(json, "announce");
        String scope = GsonHelper.getAsString(a, "scope", "player");
        if (!scope.equals("player") && !scope.equals("server")) throw new IllegalArgumentException("announce.scope must be player or server");
        return new Announce(ResourceLocation.parse(GsonHelper.getAsString(a, "sound")), GsonHelper.getAsFloat(a, "pitch", 1.0F),
                scope.equals("server"));
    }
}
