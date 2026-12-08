package com.kragnoth.hallmarked.config;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class HallmarkedConfig {
    private HallmarkedConfig() {}

    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue AUTO_REFORGE;
    public static final ModConfigSpec.DoubleValue AUTO_REFORGE_CHANCE;
    public static final ModConfigSpec.DoubleValue MAX_DAMAGE_RESISTANCE;
    public static final ModConfigSpec.BooleanValue GRADING;
    public static final ModConfigSpec.DoubleValue LUCK_FACTOR;
    public static final ModConfigSpec.BooleanValue MOB_EQUIPMENT;
    public static final ModConfigSpec.BooleanValue LOOT_TABLES;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> LOOT_EXCLUDED;
    public static final ModConfigSpec.BooleanValue APPRAISAL;
    public static final ModConfigSpec.BooleanValue WORKMANSHIP;
    public static final ModConfigSpec.DoubleValue WORKMANSHIP_LUCK;
    public static final ModConfigSpec.DoubleValue WORKMANSHIP_DURABILITY;
    public static final ModConfigSpec.BooleanValue CHARMS;
    public static final ModConfigSpec.BooleanValue WORKMANSHIP_SALVAGE;
    public static final ModConfigSpec.BooleanValue CANTRIPS;
    public static final ModConfigSpec.BooleanValue MATERIALS;
    public static final ModConfigSpec.DoubleValue WORKMANSHIP_TEMPERING;
    public static final ModConfigSpec.BooleanValue PROCS;
    public static final ModConfigSpec.BooleanValue MOB_PROCS;
    public static final ModConfigSpec.DoubleValue SMART_DROP;
    public static final ModConfigSpec.IntValue TRADE_IN;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        // Reforge materials are recipes (type hallmarked:reforge_material) and exclusions are the
        // hallmarked:equipment/excluded item tag. Both sync to clients, unlike a common config.

        b.push("Reforging");
        AUTO_REFORGE = b
                .comment("If true, equipment gets one chance to roll a quality the first time it enters a player's inventory.")
                .define("AutoReforge", true);
        AUTO_REFORGE_CHANCE = b
                .comment("Chance for that one-time roll to apply a quality.")
                .defineInRange("AutoReforgeChance", 0.5, 0.1, 1.0);
        b.pop();

        b.push("Grading");
        GRADING = b
                .comment("If true, equipment is given a grade of work (Shoddy .. Gearwrought) with rolled affixes.",
                        "Loot rolls on generation; everything else rolls the first time it enters a player's inventory.",
                        "Grade odds and affix counts live in data/<namespace>/grades/*.json.")
                .define("Enabled", true);
        LUCK_FACTOR = b
                .comment("How strongly the Luck attribute shifts grade odds. Each grade's weight is multiplied by",
                        "(1 + luck * LuckFactor * luck_scaling); luck_scaling is set per grade (negative for Shoddy).")
                .defineInRange("LuckFactor", 0.15, 0.0, 10.0);
        LOOT_TABLES = b
                .comment("If true, gear from loot tables (chests, mob and block drops, archaeology, vaults) is graded as found loot,",
                        "after every other loot modifier has run, including Iron's, LootJS scripts and other mods' additions.",
                        "If false, loot is only graded by hallmarked:grade_loot modifiers a datapack adds, and the rest on pickup (as crafted).")
                .define("LootTables", true);
        LOOT_EXCLUDED = b
                .comment("Loot tables never graded or given set pieces. A trailing * matches a prefix, e.g. \"somemod:chests/*\".",
                        "Gear from them is graded on pickup as crafted instead.")
                .defineListAllowEmpty("ExcludedLootTables", java.util.List.of(), () -> "minecraft:chests/*",
                        o -> o instanceof String str && !str.isBlank());
        MOB_EQUIPMENT = b
                .comment("If true, equipment mobs spawn with is graded (and may get a quality) when they enter the world,",
                        "using the grades' \"mob\" weights. Mobs fight with those stats, and drop graded gear.")
                .define("MobEquipment", true);
        APPRAISAL = b
                .comment("If true, found gear of grades marked \"appraise\" (Masterwork, Gearwrought, Unique by default) arrives",
                        "Unappraised: affixes hidden and dormant until struck at an Assay Anvil.",
                        "If false, nothing new is sealed, and Unappraised items a player carries are revealed automatically.",
                        "Overrides the per-grade \"appraise\" flag without a datapack edit.")
                .define("Appraisal", true);
        WORKMANSHIP = b
                .comment("If true, graded gear rolls its workmanship: its own base stats (damage, swing speed, draw, armor, toughness)",
                        "mutate inside min..max ranges from data/<namespace>/workmanship/*.json, within the grade's \"workmanship\" band.",
                        "Shown as Workmanship 1-10. Asheron's Call style: two iron swords are never quite the same.")
                .define("Workmanship", true);
        WORKMANSHIP_LUCK = b
                .comment("How strongly luck (Luck attribute + region + loot-table odds + material tier) skews workmanship rolls",
                        "toward the top (or, for bad luck, the bottom) of the grade's band. 0 = flat rolls.")
                .defineInRange("WorkmanshipLuck", 0.25, 0.0, 5.0);
        WORKMANSHIP_DURABILITY = b
                .comment("Max durability swing from workmanship: Workmanship 10 lasts this much longer, Workmanship 1 this much",
                        "shorter (0.15 = +-15 %), on top of the grade's own durability multiplier.")
                .defineInRange("WorkmanshipDurability", 0.15, 0.0, 1.0);
        CHARMS = b
                .comment("If true, better grades can roll charms: +1 (lesser) or +2 (greater) virtual levels of an enchantment",
                        "that suits the piece (data/<namespace>/charms/*.json; chances per grade under \"charms\").")
                .define("Charms", true);
        WORKMANSHIP_SALVAGE = b
                .comment("If true, workmanship changes the Smith's Scrap a grindstone gives: Workmanship 1-3 -1 (at least 1),",
                        "4-6 +0, 7-9 +1, 10 +2. Fine work is worth breaking down; poor work is fodder.")
                .define("WorkmanshipSalvage", true);
        CANTRIPS = b
                .comment("If true, better grades can roll wielder cantrips (Minor, Major, Epic, Legendary): a buff to the player",
                        "while the piece is held or worn. Only the strongest cantrip per group counts across all your gear.",
                        "Data: data/<namespace>/cantrips/*.json; chances per grade under \"cantrips\".")
                .define("Cantrips", true);
        MATERIALS = b
                .comment("If true, graded gear gets a cosmetic material in its name (Teak Bow, Wrought Iron Sword, Drowned ...).",
                        "Name only: no stats. Data: data/<namespace>/materials/*.json.")
                .define("Materials", true);
        WORKMANSHIP_TEMPERING = b
                .comment("How much workmanship tips the Ashen Altar: Ascend/Forbidden weights x (1 + (Workmanship - 5.5) * this),",
                        "the flaw's x (1 - ...). 0.08: Workmanship 10 = good x1.36 / flaw x0.64; Workmanship 1 the reverse.")
                .defineInRange("WorkmanshipTempering", 0.08, 0.0, 0.2);
        b.pop();

        b.push("Procs");
        PROCS = b.comment("Master switch for affix procs (bleed, stagger, leech, ignite, cleave, reprisal, reaper, anima).",
                        "Procs that need another mod only exist when that mod is installed.")
                .define("Enabled", true);
        MOB_PROCS = b.comment("If true, mobs wearing graded gear trigger its procs too.").define("MobsUseProcs", true);
        b.pop();

        b.push("Sets");
        SMART_DROP = b.comment("Chance that a set piece dropping for a player (chests, parcels) is a missing piece of a set",
                        "they have already started, instead of a random piece.")
                .defineInRange("SmartDropChance", 0.6, 0.0, 1.0);
        TRADE_IN = b.comment("Set pieces traded in for one Mountebank's Token (sneak + right-click a Mountebank's Coffer holding one).")
                .defineInRange("TradeInPieces", 1, 1, 64);
        b.pop();

        b.push("Balance");
        MAX_DAMAGE_RESISTANCE = b
                .comment("Upper cap for the hallmarked:damage_resistance reduction (0.8 = at most 80% less damage).")
                .defineInRange("MaxDamageResistance", 0.8, 0.0, 0.95);
        b.pop();

        SPEC = b.build();
    }
}
