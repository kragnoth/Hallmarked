package com.kragnoth.hallmarked.grade;

import com.kragnoth.hallmarked.api.event.GradeRollEvent;
import com.kragnoth.hallmarked.api.event.ItemGradedEvent;
import com.kragnoth.hallmarked.config.HallmarkedConfig;
import com.kragnoth.hallmarked.quality.Equipment;
import com.kragnoth.hallmarked.registry.HMRegistries;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.jspecify.annotations.Nullable;

/** Rolls grades and affixes, and keeps the item's display name in step with them. */
public final class Grading {
    private Grading() {}

    public static final DataStore<Affix> AFFIXES = new DataStore<>("affixes", Affix::parse, Affix::name, Affix::source);
    public static final DataStore<Grade> GRADES = new DataStore<>("grades", Grade::parse, Grade::name, Grade::source);
    public static final DataStore<Fusion> FUSIONS = new DataStore<>("fusions", Fusion::parse, Fusion::name, Fusion::source);
    /** Server-only: where a roll happens adjusts its odds. */
    public static final DataStore<Region> REGIONS = new DataStore<>("regions", Region::parse, Region::name, Region::source);
    public static final DataStore<Unique> UNIQUES = new DataStore<>("uniques", Unique::parse, Unique::name, Unique::source);
    /** Workmanship stats: the item's own base stats, rolled min..max like an affix (data: workmanship/*.json). */
    public static final DataStore<WorkStat> WORKMANSHIP = new DataStore<>("workmanship", WorkStat::parse, WorkStat::name, WorkStat::source);
    /** Charms: lesser/greater virtual enchantment levels (data: charms/*.json). */
    public static final DataStore<CharmDef> CHARMS = new DataStore<>("charms", CharmDef::parse, CharmDef::name, CharmDef::source);
    /** Wielder cantrips, Minor..Legendary (data: cantrips/*.json). */
    public static final DataStore<CantripDef> CANTRIPS = new DataStore<>("cantrips", CantripDef::parse, CantripDef::name, CantripDef::source);
    /** Cosmetic materials: a word in the name (data: materials/*.json). Server-side; the name carries it to clients. */
    public static final DataStore<MaterialDef> MATERIALS = new DataStore<>("materials", MaterialDef::parse, MaterialDef::name, MaterialDef::source);
    /** Grade given to uniques (data: grades/unique.json, weights 0 so it never rolls normally). */
    public static final String UNIQUE_GRADE = "hallmarked.grade.unique";

    @Nullable
    public static Unique uniqueOf(ItemStack stack) {
        return UNIQUES.get(stack.get(HMRegistries.UNIQUE.get()));
    }

    /** Found gear may become a unique: each unique for this base item gets its own chance for the source. */
    @Nullable
    private static Unique rollUnique(ItemStack stack, String source, RandomSource random) {
        if (SOURCE_CRAFTED.equals(source) || GRADES.get(UNIQUE_GRADE) == null) return null;
        for (Unique u : UNIQUES.all()) {
            double c = u.chance(source);
            if (c > 0 && u.items().test(stack) && random.nextDouble() < c) return u;
        }
        return null;
    }

    public static final String SOURCE_CRAFTED = "crafted";
    public static final String SOURCE_LOOT = "loot";
    public static final String SOURCE_MOB = "mob";

    @Nullable
    public static GradeData dataOf(ItemStack stack) {
        return stack.get(HMRegistries.GRADE.get());
    }

    @Nullable
    public static Grade gradeOf(ItemStack stack) {
        GradeData d = dataOf(stack);
        return d == null ? null : GRADES.get(d.grade());
    }

    public static boolean canGrade(ItemStack stack) {
        return !stack.isEmpty() && Equipment.categoryOf(stack) != null; // excluded tag is checked inside categoryOf
    }

    // ---- Grade selection -------------------------------------------------------------------

    /** Where and for whom a roll happens; any field may be null. */
    /** @param table the loot table being rolled, when the item comes from one (for per-table odds) */
    public record Context(@Nullable Player player, @Nullable Level level, @Nullable Vec3 pos,
                          net.minecraft.resources.@Nullable Identifier table) {
        public static final Context NONE = new Context(null, null, null);

        public Context(@Nullable Player player, @Nullable Level level, @Nullable Vec3 pos) {
            this(player, level, pos, null);
        }

        public static Context of(Player player) {
            return new Context(player, player.level(), player.position());
        }
    }

    /**
     * Weighted pick. Luck multiplies each grade's weight by (1 + luck * LuckFactor * luck_scaling), floored at 10%,
     * then {@link GradeRollEvent} listeners may adjust the weights.
     */
    @Nullable
    public static Grade pickGrade(ItemStack stack, String source, double luck, RandomSource random, Context ctx) {
        return pickGrade(gradeWeights(stack, source, luck, ctx), random);
    }

    @Nullable
    private static Grade pickGrade(Map<Grade, Double> w, RandomSource random) {
        double total = 0;
        for (double v : w.values()) total += v;
        if (total <= 0) return null;
        double pick = random.nextDouble() * total;
        Grade last = null;
        for (Map.Entry<Grade, Double> e : w.entrySet()) {
            last = e.getKey();
            pick -= e.getValue();
            if (pick < 0) return last;
        }
        return last;
    }

    /** Final per-grade weights for one roll: source weight, luck, regions, then {@link GradeRollEvent} listeners. */
    public static Map<Grade, Double> gradeWeights(ItemStack stack, String source, double luck, Context ctx) {
        double factor = HallmarkedConfig.LUCK_FACTOR.get();
        List<Grade> grades = new ArrayList<>(GRADES.all());
        // Regions: luck adds, grade multipliers multiply.
        Map<String, Double> regionMult = new java.util.HashMap<>();
        for (Region r : REGIONS.all()) {
            if (!r.matches(source, ctx.level(), ctx.pos())) continue;
            r.gradeMultipliers().forEach((k, v) -> regionMult.merge(k, v, (a, b) -> a * b));
        }
        luck = effectiveLuck(stack, source, luck, ctx);
        Map<Grade, Double> base = new LinkedHashMap<>();
        for (Grade g : grades) {
            double mult = Math.max(0.1, 1.0 + luck * factor * g.luckScaling());
            base.put(g, g.weight(source) * mult * regionMult.getOrDefault(g.name(), 1.0));
        }
        GradeRollEvent event = NeoForge.EVENT_BUS.post(
                new GradeRollEvent(stack.copy(), source, luck, ctx.player(), ctx.level(), ctx.pos(), base));
        Map<Grade, Double> out = new LinkedHashMap<>();
        for (Grade g : grades) out.put(g, Math.max(0, event.getWeight(g.name())));
        return out;
    }

    /** The roller's luck plus every matching region, the loot table's odds entry and the item's material tier. */
    public static double effectiveLuck(ItemStack stack, String source, double luck, Context ctx) {
        for (Region r : REGIONS.all()) if (r.matches(source, ctx.level(), ctx.pos())) luck += r.luck();
        luck += com.kragnoth.hallmarked.tier.LootOdds.forTable(ctx.table()).luck();
        var itemTier = com.kragnoth.hallmarked.tier.ItemTier.of(stack);
        if (itemTier != null) luck += itemTier.luck();
        return luck;
    }

    /** Chance (0..1) that a found item of this base becomes some unique, for the given source. */
    public static double uniqueChance(ItemStack stack, String source) {
        if (SOURCE_CRAFTED.equals(source) || GRADES.get(UNIQUE_GRADE) == null) return 0;
        double none = 1;
        for (Unique u : UNIQUES.all()) {
            double c = u.chance(source);
            if (c > 0 && u.items().test(stack)) none *= 1 - c;
        }
        return 1 - none;
    }

    // ---- Affix rolling ---------------------------------------------------------------------

    public static List<Affix> pool(ItemStack stack, Affix.Type type) {
        List<Affix> out = new ArrayList<>();
        for (Affix a : AFFIXES.all()) {
            if (a.type() == type && a.weight() > 0 && Equipment.applied(a, stack) != null && a.fits(stack)) out.add(a);
        }
        return out;
    }

    @Nullable
    private static Affix pickFrom(List<Affix> pool, Set<String> usedGroups, RandomSource random) {
        long total = 0;
        for (Affix a : pool) if (!usedGroups.contains(a.group())) total += a.weight();
        if (total <= 0) return null;
        long pick = (long) (random.nextDouble() * total);
        for (Affix a : pool) {
            if (usedGroups.contains(a.group())) continue;
            pick -= a.weight();
            if (pick < 0) return a;
        }
        return null;
    }

    public static List<GradeData.Rolled> rollAffixes(ItemStack stack, Grade grade, RandomSource random) {
        List<GradeData.Rolled> out = new ArrayList<>();
        Set<String> used = new HashSet<>();
        float span = grade.rollMax() - grade.rollMin();

        if (grade.flaws() > 0) {
            List<Affix> flaws = pool(stack, Affix.Type.FLAW);
            for (int i = 0; i < grade.flaws(); i++) {
                Affix a = pickFrom(flaws, used, random);
                if (a == null) break;
                used.add(a.group());
                out.add(new GradeData.Rolled(a.name(), grade.rollMin() + random.nextFloat() * span));
            }
            return out;
        }

        int count = grade.minAffixes() + (grade.maxAffixes() > grade.minAffixes()
                ? random.nextInt(grade.maxAffixes() - grade.minAffixes() + 1) : 0);
        List<Affix> prefixes = pool(stack, Affix.Type.PREFIX);
        List<Affix> suffixes = pool(stack, Affix.Type.SUFFIX);
        int p = 0, s = 0;
        for (int i = 0; i < count; i++) {
            boolean canP = p < grade.maxPrefixes() && pickFrom(prefixes, used, random) != null;
            boolean canS = s < grade.maxSuffixes() && pickFrom(suffixes, used, random) != null;
            if (!canP && !canS) break;
            boolean takePrefix = canP && (!canS || random.nextBoolean());
            Affix a = pickFrom(takePrefix ? prefixes : suffixes, used, random);
            if (a == null) break;
            used.add(a.group());
            if (takePrefix) p++; else s++;
            out.add(new GradeData.Rolled(a.name(), grade.rollMin() + random.nextFloat() * span));
        }
        // Prefixes first, then suffixes: reads naturally in the tooltip and name.
        out.sort((x, y) -> Integer.compare(typeOrder(x), typeOrder(y)));
        return out;
    }

    private static int typeOrder(GradeData.Rolled r) {
        Affix a = AFFIXES.get(r.affix());
        return a == null ? 3 : a.type().ordinal();
    }

    /** Rolls and stamps a grade (plus affixes and title) onto the stack. */
    public static boolean grade(ItemStack stack, String source, double luck, RandomSource random, Context ctx) {
        return grade(stack, source, luck, random, ctx, false);
    }

    /**
     * As above. With {@code deferAnnounce}, the fanfare isn't played now: the stack is marked and announced the first
     * time it enters a player's inventory (for loot and mob gear, which may never reach one).
     */
    public static boolean grade(ItemStack stack, String source, double luck, RandomSource random, Context ctx, boolean deferAnnounce) {
        Unique unique = rollUnique(stack, source, random);
        if (unique == null && com.kragnoth.hallmarked.sets.Sets.tryRoll(stack, source, random)) {
            if (!SOURCE_CRAFTED.equals(source)) stack.set(HMRegistries.FOUND.get(), true);
            return true; // a set piece: fixed by its set, so nothing to roll or report
        }
        Grade g = unique != null ? GRADES.get(UNIQUE_GRADE) : pickGrade(stack, source, luck, random, ctx);
        if (g == null) return false;
        if (unique != null) stack.set(HMRegistries.UNIQUE.get(), unique.name());
        GradeData rolled = unique != null ? new GradeData(g.name(), List.of(), "", "")
                : rollCapped(stack, g, source, luck, random, ctx);
        ItemGradedEvent event = NeoForge.EVENT_BUS.post(new ItemGradedEvent(stack.copy(), source, ctx.player(), ctx.level(), rolled));
        GradeData result = event.getResult() != null ? event.getResult() : rolled; // never leave an item ungraded (would re-roll forever)
        stack.set(HMRegistries.GRADE.get(), result);
        Grade finalGrade = GRADES.get(result.grade());
        // Found (not crafted) top-grade gear arrives Unappraised; its fanfare waits for the reveal at the anvil.
        boolean sealedAway = finalGrade != null && finalGrade.appraise()
                && com.kragnoth.hallmarked.config.HallmarkedConfig.APPRAISAL.get() && !SOURCE_CRAFTED.equals(source);
        if (sealedAway) stack.set(HMRegistries.UNAPPRAISED.get(), true);
        if (!SOURCE_CRAFTED.equals(source)) stack.set(HMRegistries.FOUND.get(), true);
        refreshName(stack);
        Durability.apply(stack);
        if (!sealedAway && finalGrade != null && finalGrade.announce() != null) {
            if (deferAnnounce) stack.set(HMRegistries.PENDING_ANNOUNCE.get(), true);
            else if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) announce(sp, stack, finalGrade);
        }
        return true;
    }

    /** Rolls the contents of a picked grade within the item's material tier: its grade and roll caps, and roll bonus. */
    private static GradeData rollCapped(ItemStack stack, Grade g, String source, double luck, RandomSource random, Context ctx) {
        float rollCap = 1f;
        Cap cap = capFor(stack, ctx);
        if (cap != null) {
            if (g.rank() > cap.grade().rank()) g = cap.overflow();
            rollCap = cap.maxRoll();
        }
        var tier = com.kragnoth.hallmarked.tier.ItemTier.of(stack);
        float rollBonus = tier == null ? 0f : tier.rollBonus();
        return capRolls(boostRolls(rollData(stack, g, random, effectiveLuck(stack, source, luck, ctx), ctx), rollBonus), rollCap);
    }

    /**
     * Replaces a flawed grade with one that has no flaws, at crafting odds (see {@code SettingRight}). Anything on the
     * piece that isn't a flaw stays: its curse if it has one, enchantments, inlays, material and where it came from.
     */
    public static boolean regradeSound(ItemStack stack, double luck, RandomSource random, Context ctx) {
        Map<Grade, Double> weights = gradeWeights(stack, SOURCE_CRAFTED, luck, ctx);
        weights.keySet().removeIf(g -> g.flaws() > 0);
        Grade g = pickGrade(weights, random);
        if (g == null) return false;
        GradeData old = dataOf(stack);
        GradeData rolled = rollCapped(stack, g, SOURCE_CRAFTED, luck, random, ctx);
        Grade capped = GRADES.get(rolled.grade());
        if (capped != null && capped.flaws() > 0) return false; // a pack capped this material at a flawed grade
        List<GradeData.Rolled> affixes = new ArrayList<>(rolled.affixes());
        if (old != null) {
            for (GradeData.Rolled r : old.affixes()) {
                Affix a = AFFIXES.get(r.affix());
                if (a != null && a.type() != Affix.Type.FLAW && affixes.stream().noneMatch(o -> o.affix().equals(r.affix()))) affixes.add(r);
            }
        }
        rolled = rolled.withAffixes(affixes);
        ItemGradedEvent event = NeoForge.EVENT_BUS.post(
                new ItemGradedEvent(stack.copy(), SOURCE_CRAFTED, ctx.player(), ctx.level(), rolled));
        GradeData result = event.getResult() != null ? event.getResult() : rolled;
        stack.set(HMRegistries.GRADE.get(), result);
        refreshName(stack);
        Durability.apply(stack);
        Grade finalGrade = GRADES.get(result.grade());
        if (finalGrade != null && finalGrade.announce() != null && ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) {
            announce(sp, stack, finalGrade);
        }
        return true;
    }

    /** Plays a deferred fanfare (see {@link #grade(ItemStack, String, double, RandomSource, Context, boolean)}) once. */
    public static void announcePending(net.minecraft.server.level.ServerPlayer player, ItemStack stack) {
        if (stack.remove(HMRegistries.PENDING_ANNOUNCE.get()) == null) return;
        if (isUnappraised(stack)) return; // sealed since: the reveal at the anvil has the fanfare
        Grade g = gradeOf(stack);
        if (g != null && g.announce() != null) announce(player, stack, g);
    }

    /** The effective material-tier cap for this item and roll, or null when uncapped. */
    public record Cap(Grade grade, Grade overflow, float maxRoll, com.kragnoth.hallmarked.tier.ItemTier tier, int shift) {}

    @Nullable
    public static Cap capFor(ItemStack stack, Context ctx) {
        var tier = com.kragnoth.hallmarked.tier.ItemTier.of(stack);
        if (tier == null || tier.maxGrade() == null) return null;
        Grade top = findGrade(tier.maxGrade());
        if (top == null) return null;
        int shift = com.kragnoth.hallmarked.tier.LootOdds.forTable(ctx.table()).capShift();
        int allowed = top.rank() + shift;
        Grade best = null;
        for (Grade x : GRADES.all()) {
            if (x.name().equals(UNIQUE_GRADE) || x.rank() > allowed || x.weights().values().stream().allMatch(w -> w <= 0)) continue;
            if (best == null || x.rank() > best.rank()) best = x;
        }
        if (best == null) return null;
        // Lifted past its cap by a special table: the work is exceptional, so the roll cap goes too.
        Grade overflow = findGrade(tier.overflowGrade());
        if (overflow == null || overflow.rank() > best.rank()) overflow = best;
        return new Cap(best, overflow, shift > 0 ? 1f : tier.maxRoll(), tier, shift);
    }

    /** Moves prefix and suffix rolls (not flaws) {@code bonus} of the way toward 1.0. */
    private static GradeData boostRolls(GradeData d, float bonus) {
        if (bonus <= 0f) return d;
        List<GradeData.Rolled> out = new ArrayList<>();
        for (GradeData.Rolled r : d.affixes()) {
            Affix a = AFFIXES.get(r.affix());
            boolean flaw = a != null && a.type().drawback();
            out.add(flaw ? r : new GradeData.Rolled(r.affix(), r.roll() + (1f - r.roll()) * bonus));
        }
        List<GradeData.Rolled> work = new ArrayList<>();
        for (GradeData.Rolled r : d.work()) work.add(new GradeData.Rolled(r.affix(), r.roll() + (1f - r.roll()) * bonus));
        return d.withAffixes(out).withWork(work);
    }

    /** Clamps prefix and suffix rolls (not flaws) to {@code max}. */
    private static GradeData capRolls(GradeData d, float max) {
        if (max >= 1f) return d;
        List<GradeData.Rolled> out = new ArrayList<>();
        for (GradeData.Rolled r : d.affixes()) {
            Affix a = AFFIXES.get(r.affix());
            boolean flaw = a != null && a.type().drawback();
            out.add(flaw || r.roll() <= max ? r : new GradeData.Rolled(r.affix(), max));
        }
        List<GradeData.Rolled> work = new ArrayList<>();
        for (GradeData.Rolled r : d.work()) work.add(r.roll() <= max ? r : new GradeData.Rolled(r.affix(), max));
        return d.withAffixes(out).withWork(work);
    }

    public static boolean isUnappraised(ItemStack stack) {
        return stack.getOrDefault(HMRegistries.UNAPPRAISED.get(), false);
    }

    /** Reveals an unappraised item (Assay Anvil): affixes become active, the real name appears, fanfare plays. */
    public static void appraise(ItemStack stack, net.minecraft.server.level.@Nullable ServerPlayer player) {
        stack.remove(HMRegistries.UNAPPRAISED.get());
        refreshName(stack);
        Grade g = gradeOf(stack);
        if (player != null && g != null && g.announce() != null) announce(player, stack, g);
    }

    /** Sound + action bar for the finder; server-wide grades also get a chat line for everyone. */
    public static void announce(net.minecraft.server.level.ServerPlayer player, ItemStack stack, Grade g) {
        Grade.Announce a = g.announce();
        net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.get(a.sound()).ifPresent(sound ->
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(sound,
                        net.minecraft.sounds.SoundSource.PLAYERS, player.getX(), player.getY(), player.getZ(), 1.0F, a.pitch(),
                        player.getRandom().nextLong())));
        Component gradeName = Component.translatable(g.name()).withStyle(g.color());
        player.sendSystemMessage(Component.translatable("hallmarked.announce.found", gradeName, stack.getHoverName()), true);
        if (a.serverWide()) {
            player.level().getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("hallmarked.announce.server", player.getDisplayName(), gradeName, stack.getHoverName()), false);
        }
    }

    /** Rolls affixes and title words for a given grade without stamping anything. */
    public static GradeData rollData(ItemStack stack, Grade g, RandomSource random) {
        return rollData(stack, g, random, 0.0, Context.NONE);
    }

    /** As above, with workmanship and cantrip tiers skewed by {@code luck}, and material by where the roll happens. */
    public static GradeData rollData(ItemStack stack, Grade g, RandomSource random, double luck, Context ctx) {
        if (!Double.isFinite(luck)) luck = 0.0;
        List<GradeData.Rolled> affixes = rollAffixes(stack, g, random);
        String a = g.titled() ? TitleWords.randomFirst(random) : "";
        String b = g.titled() ? TitleWords.randomSecond(random) : "";
        // keep an existing material (re-rolls at the Ashen Altar, gambling): a piece doesn't change what it's made of
        GradeData old = dataOf(stack);
        String material = old != null && !old.material().isEmpty() ? old.material() : rollMaterial(stack, random, ctx);
        return new GradeData(g.name(), affixes, a, b, rollWork(stack, g, random, luck), rollCharms(stack, g, random, ctx.level()),
                rollCantrips(stack, g, random, luck), material);
    }

    /**
     * Wielder cantrips by grade: per slot, Legendary, Epic, Major then Minor are checked in turn (a tier is skipped while
     * luck is below its {@code min_luck}); one cantrip per group on an item, picked by weight among those that fit it.
     */
    public static List<GradeData.Charm> rollCantrips(ItemStack stack, Grade g, RandomSource random, double luck) {
        if (g.cantripSlots() <= 0 || !HallmarkedConfig.CANTRIPS.get()) return List.of();
        List<GradeData.Charm> out = new ArrayList<>();
        Set<String> groups = new HashSet<>();
        for (int slot = 0; slot < g.cantripSlots(); slot++) {
            double p = random.nextDouble();
            int tier = 0;
            for (int t = 3; t >= 0; t--) {
                if (luck < g.cantripMinLuck()[t]) continue;
                if (p < g.cantripChance()[t]) { tier = t + 1; break; }
                p -= g.cantripChance()[t];
            }
            if (tier == 0) continue;
            List<CantripDef> pool = new ArrayList<>();
            long total = 0;
            for (CantripDef c : CANTRIPS.all()) {
                if (c.weight() <= 0 || groups.contains(c.group()) || !c.fits(stack) || Equipment.applied(c, stack) == null) continue;
                pool.add(c);
                total += c.weight();
            }
            if (total <= 0) break;
            long pick = (long) (random.nextDouble() * total);
            for (CantripDef c : pool) {
                pick -= c.weight();
                if (pick < 0) {
                    out.add(new GradeData.Charm(c.name(), tier));
                    groups.add(c.group());
                    break;
                }
            }
        }
        return out;
    }

    /** A cosmetic material for the name ("" for none): see {@link MaterialDef}. */
    public static String rollMaterial(ItemStack stack, RandomSource random, Context ctx) {
        if (!HallmarkedConfig.MATERIALS.get()) return "";
        List<MaterialDef> fit = new ArrayList<>();
        for (MaterialDef m : MATERIALS.all()) {
            if (m.weight() > 0 && m.fitsBase(stack) && m.fitsPlace(ctx.table(), ctx.level())) fit.add(m);
        }
        java.util.TreeSet<Integer> prios = new java.util.TreeSet<>(java.util.Comparator.reverseOrder());
        for (MaterialDef m : fit) prios.add(m.priority());
        for (int prio : prios) {
            List<MaterialDef> tier = new ArrayList<>();
            long total = 0;
            double chance = 0;
            for (MaterialDef m : fit) if (m.priority() == prio) { tier.add(m); total += m.weight(); chance = Math.max(chance, m.chance()); }
            if (total <= 0 || random.nextDouble() >= chance) continue;
            long pick = (long) (random.nextDouble() * total);
            for (MaterialDef m : tier) {
                pick -= m.weight();
                if (pick < 0) return m.name();
            }
        }
        return "";
    }

    // ---- Workmanship and charms (Asheron's Call-style mutation and cantrips) ------------------

    /**
     * One roll per workmanship stat that applies to this item, inside the grade's band. Luck skews each roll toward the
     * top of the band (and bad luck toward the bottom), like AC's treasure "quality": the band is the same, the odds
     * within it move. A unit roll u becomes 1-(1-u)^k for luck > 0 or u^k for luck < 0, k = 1 + |luck| * WorkmanshipLuck.
     */
    public static List<GradeData.Rolled> rollWork(ItemStack stack, Grade g, RandomSource random, double luck) {
        if (!HallmarkedConfig.WORKMANSHIP.get()) return List.of();
        List<GradeData.Rolled> out = new ArrayList<>();
        double k = 1.0 + Math.abs(luck) * HallmarkedConfig.WORKMANSHIP_LUCK.get();
        java.util.Set<net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute>> own = new java.util.HashSet<>();
        for (var e : Marks.ownModifiers(stack).modifiers()) {
            // only a real base stat counts (iron armor carries a toughness modifier of 0: nothing to scale)
            if (e.attribute().value().getDefaultValue() + e.modifier().amount() != 0) own.add(e.attribute());
        }
        for (WorkStat stat : WORKMANSHIP.all()) {
            if (stat.weight() <= 0 || !stat.fits(stack)) continue;
            Equipment.Applied ap = Equipment.applied(stat, stack);
            if (ap == null) continue;
            // A stat made only of "base" lines does nothing on an item without those base stats (no toughness on iron
            // armor): don't roll it, so it can't drag the Workmanship number around.
            boolean any = false;
            for (WorkStat.Mod m : stat.section(ap.section())) {
                if (!m.base() || m.attribute().map(own::contains).orElse(false)) { any = true; break; }
            }
            if (!any) continue;
            double u = random.nextDouble();
            u = luck >= 0 ? 1.0 - Math.pow(1.0 - u, k) : Math.pow(u, k);
            out.add(new GradeData.Rolled(stat.name(), (float) (g.workMin() + u * (g.workMax() - g.workMin()))));
        }
        return out;
    }

    /** Charms by grade: per slot, a greater charm at {@code charms.greater}, else a lesser one at {@code charms.lesser}. */
    public static List<GradeData.Charm> rollCharms(ItemStack stack, Grade g, RandomSource random, @Nullable Level level) {
        if (g.charmMax() <= 0 || (g.charmLesser() <= 0 && g.charmGreater() <= 0) || !HallmarkedConfig.CHARMS.get()) return List.of();
        net.minecraft.core.RegistryAccess access = level != null ? level.registryAccess() : null;
        if (access == null) {
            var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
            if (server == null) return List.of();
            access = server.registryAccess();
        }
        var registry = access.lookup(net.minecraft.core.registries.Registries.ENCHANTMENT).orElse(null);
        if (registry == null) return List.of();
        List<GradeData.Charm> out = new ArrayList<>();
        List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>> taken = new ArrayList<>();
        for (var e : net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantmentsForCrafting(stack).keySet()) taken.add(e);
        for (int slot = 0; slot < g.charmMax(); slot++) {
            double p = random.nextDouble();
            int tier = p < g.charmGreater() ? 2 : p < g.charmGreater() + g.charmLesser() ? 1 : 0;
            if (tier == 0) continue;
            List<CharmDef> pool = new ArrayList<>();
            List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>> holders = new ArrayList<>();
            long total = 0;
            for (CharmDef c : CHARMS.all()) {
                if (c.weight() <= 0 || !c.fits(stack)) continue;
                var h = registry.get(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT, c.enchantment()));
                if (h.isEmpty() || !h.get().value().canEnchant(stack)) continue;
                boolean clash = false;
                for (var t : taken) {
                    if (t.equals(h.get()) || !net.minecraft.world.item.enchantment.Enchantment.areCompatible(t, h.get())) { clash = true; break; }
                }
                if (clash) continue;
                pool.add(c);
                holders.add(h.get());
                total += c.weight();
            }
            if (total <= 0) break;
            long pick = (long) (random.nextDouble() * total);
            for (int i = 0; i < pool.size(); i++) {
                pick -= pool.get(i).weight();
                if (pick < 0) {
                    out.add(new GradeData.Charm(pool.get(i).name(), tier));
                    taken.add(holders.get(i));
                    break;
                }
            }
        }
        return out;
    }

    /**
     * Smith's Scrap from salvaging a piece, on top of its grade's: AC's salvage yield followed workmanship.
     * Workmanship 1-3: -1 (never below 1 in total), 4-6: 0, 7-9: +1, 10: +2.
     */
    public static int workSalvageBonus(@Nullable GradeData d) {
        if (d == null || d.work().isEmpty() || !HallmarkedConfig.WORKMANSHIP_SALVAGE.get()) return 0;
        int wm = d.workmanship();
        return wm <= 3 ? -1 : wm <= 6 ? 0 : wm <= 9 ? 1 : 2;
    }

    /**
     * Ashen Altar odds by workmanship (AC: tinkering success followed workmanship): the good outcomes' weights are scaled
     * by 1 + (wm - 5.5) * WorkmanshipTempering, the flaw's by 1 - that. Neutral (1.0) without workmanship.
     */
    public static double temperBias(@Nullable GradeData d) {
        if (d == null || d.work().isEmpty()) return 0.0;
        return (d.workmanship() - 5.5) * HallmarkedConfig.WORKMANSHIP_TEMPERING.get();
    }

    /** Max-durability multiplier from workmanship: neutral at the middle of the scale, +-WorkmanshipDurability at the ends. */
    public static double workDurability(@Nullable GradeData d) {
        if (d == null || d.work().isEmpty()) return 1.0;
        double sum = 0;
        for (GradeData.Rolled r : d.work()) sum += Math.max(0f, Math.min(1f, r.roll()));
        return 1.0 + (sum / d.work().size() - 0.5) * 2.0 * HallmarkedConfig.WORKMANSHIP_DURABILITY.get();
    }

    /** Looks up a grade by full name or short id ("masterwork" -> "hallmarked.grade.masterwork"). */
    @Nullable
    public static Grade findGrade(String nameOrId) {
        Grade g = GRADES.get(nameOrId);
        if (g != null) return g;
        g = GRADES.get("hallmarked.grade." + nameOrId);
        if (g != null) return g;
        for (Grade x : GRADES.all()) if (x.name().endsWith("." + nameOrId)) return x;
        return null;
    }

    // ---- Fusion ----------------------------------------------------------------------------

    /** A fused pair: indices into {@link GradeData#affixes()}. */
    public record Fused(Fusion fusion, int first, int second) {}

    /**
     * Pairs up rolled affixes that match a fusion. Each affix joins at most one fusion; higher priority
     * fusions claim first, then data order. Derived on demand, never stored, so fusion data can change freely.
     */
    public static List<Fused> fusions(GradeData d) {
        List<Fused> out = new ArrayList<>();
        if (d == null || d.affixes().size() < 2) return out;
        List<Fusion> all = new ArrayList<>(FUSIONS.all());
        all.sort((a, b) -> Integer.compare(b.priority(), a.priority()));
        boolean[] used = new boolean[d.affixes().size()];
        for (Fusion f : all) {
            int a = indexOf(d, f.parts().get(0), used);
            int b = indexOf(d, f.parts().get(1), used);
            if (a < 0 || b < 0 || a == b) continue;
            used[a] = true;
            used[b] = true;
            out.add(new Fused(f, Math.min(a, b), Math.max(a, b)));
        }
        return out;
    }

    private static int indexOf(GradeData d, String affix, boolean[] used) {
        for (int i = 0; i < d.affixes().size(); i++) {
            if (!used[i] && d.affixes().get(i).affix().equals(affix)) return i;
        }
        return -1;
    }

    /** Fused pair this affix index belongs to, if any. */
    @Nullable
    public static Fused fusedAt(List<Fused> fused, int index) {
        for (Fused f : fused) if (f.first() == index || f.second() == index) return f;
        return null;
    }

    // ---- Names -----------------------------------------------------------------------------

    /**
     * The name a graded item should carry, or null to leave the vanilla name alone.
     * Titled grades: "Ashen Vow". Otherwise: "[Prefix] Item [Suffix]" from the first prefix/flaw and first suffix.
     */
    @Nullable
    public static Component desiredName(ItemStack stack) {
        GradeData d = dataOf(stack);
        Grade g = d == null ? null : GRADES.get(d.grade());
        if (g == null) return tintedName(stack, findGrade("common"));

        if (isUnappraised(stack)) {
            return Component.translatable("hallmarked.name.unappraised", madeName(stack, d, false)).withStyle(g.color());
        }
        Unique unique = uniqueOf(stack);
        if (unique != null) return Component.translatable(unique.name()).withStyle(g.color());
        var setPiece = com.kragnoth.hallmarked.sets.Sets.defOf(stack);
        if (setPiece != null) return Component.translatable(setPiece.name()).withStyle(g.color());
        List<Fused> fused = fusions(d);

        if (g.titled() && d.titled()) {
            // A fusion's title noun replaces the second word, so the name says what the piece does.
            // Words are passed as plain Strings, not Component.literal: literal args collapse to strings on save,
            // so a Component would never compare equal after a reload and the name would be rewritten every scan.
            Object second = d.titleSecond();
            for (Fused f : fused) {
                if (f.fusion().title() != null) {
                    second = Component.translatable(f.fusion().title());
                    break;
                }
            }
            return Component.translatable("hallmarked.name.title", d.titleFirst(), second).withStyle(g.color());
        }

        // Display units in roll order: a fusion stands in for both its parts.
        String prefix = null, suffix = null;
        for (int i = 0; i < d.affixes().size(); i++) {
            Fused f = fusedAt(fused, i);
            String key;
            Affix.Type type;
            if (f != null) {
                if (f.first() != i) continue; // count each fusion once
                key = f.fusion().name();
                type = f.fusion().type();
            } else {
                Affix a = AFFIXES.get(d.affixes().get(i).affix());
                if (a == null) continue;
                key = a.name();
                type = a.type();
            }
            if (prefix == null && (type == Affix.Type.PREFIX || type.drawback())) prefix = key;
            else if (suffix == null && type == Affix.Type.SUFFIX) suffix = key;
        }
        if (prefix == null && suffix == null) {
            Component tinted = tintedName(stack, g);
            if (tinted != null) return tinted;
            // Plain work: "[Workmanship word] [Material] Item" - Flawless Teak Bow, Crude Hammered Iron Sword. Unstyled, so
            // the item's rarity colour still shows; nothing to add -> leave the vanilla name alone.
            if (d.material().isEmpty() && workWord(d.workmanship()) == null) return null;
            return madeName(stack, d, true);
        }

        MutableComponent name = madeName(stack, d, false).copy();
        if (prefix != null) name = Component.translatable("hallmarked.name.prefixed", Component.translatable(prefix), name);
        if (suffix != null) name = Component.translatable("hallmarked.name.suffixed", name, Component.translatable(suffix));
        return name.withStyle(g.color());
    }

    /** Plain-named items with inlays get their grade's inlay tint (Common: copper), so homebrew work stands out. */
    @Nullable
    private static Component tintedName(ItemStack stack, @Nullable Grade g) {
        if (g == null || g.inlayTint() == null) return null;
        if (stack.getOrDefault(HMRegistries.INLAYS.get(), List.of()).isEmpty() && !stack.has(HMRegistries.SEALED_INLAY.get())) return null;
        return Component.translatable("hallmarked.name.tinted", madeName(stack, dataOf(stack), true))
                .withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(g.inlayTint()));
    }

    /**
     * The base item dressed with its cosmetic material and, if {@code withWork}, its workmanship word (only at the ends of
     * the scale: Botched / Crude ... Fine / Flawless / Incomparable / Priceless). Returns {@link #baseName} itself when
     * there is nothing to add.
     */
    public static Component madeName(ItemStack stack, @Nullable GradeData d, boolean withWork) {
        Component base = baseName(stack);
        if (d == null) return base;
        Component out = base;
        if (!d.material().isEmpty()) out = Component.translatable("hallmarked.name.made", Component.translatable(d.material()), out);
        String word = withWork ? workWord(d.workmanship()) : null;
        if (word != null) out = Component.translatable("hallmarked.name.made", Component.translatable(word), out);
        return out;
    }

    /** Name adjective for a workmanship level, or null in the unremarkable middle (3-6). */
    @Nullable
    public static String workWord(int wm) {
        return wm <= 0 || (wm >= 3 && wm <= 6) ? null : "hallmarked.workmanship.adj." + wm;
    }

    /** Keeps ITEM_NAME in step with the grade and the current base item (e.g. after a netherite upgrade). */
    public static void refreshName(ItemStack stack) {
        captureBaseName(stack);
        Component want = desiredName(stack);
        Component current = stack.get(DataComponents.ITEM_NAME);
        if (want == null) {
            // Grade gone or no longer named (e.g. data changed on /reload): drop a name we generated, keep anyone else's.
            if (isOurName(current)) {
                Component base = stack.get(HMRegistries.BASE_NAME.get());
                stack.set(DataComponents.ITEM_NAME, base != null ? base : stack.getItem().components().get(DataComponents.ITEM_NAME));
                stack.remove(HMRegistries.BASE_NAME.get());
            }
            return;
        }
        if (!want.equals(current)) stack.set(DataComponents.ITEM_NAME, want);
    }

    /**
     * The name to build on: a non-Hallmarked item_name another mod or loot table gave this stack, else the item's
     * own default name (which follows the item, e.g. through a netherite upgrade).
     */
    public static Component baseName(ItemStack stack) {
        Component base = stack.get(HMRegistries.BASE_NAME.get());
        if (base != null) return base;
        Component proto = stack.getItem().components().get(DataComponents.ITEM_NAME);
        return proto != null ? proto : Component.translatable(stack.getItem().getDescriptionId());
    }

    /** Before our first rename, stash any item_name that was patched onto this stack by someone else. */
    private static void captureBaseName(ItemStack stack) {
        Component kept = stack.get(HMRegistries.BASE_NAME.get());
        if (kept != null) {
            if (!isOurName(kept)) return;
            stack.remove(HMRegistries.BASE_NAME.get()); // before 1.24.1 a unique's or set piece's own name was stashed here
        }
        // 26.1.2: DataComponentPatch has no get(type); find the entry (present = patched in, empty = removed).
        java.util.Optional<?> patched = null;
        for (var e : stack.getComponentsPatch().entrySet())
            if (e.getKey() == DataComponents.ITEM_NAME) patched = e.getValue();
        if (patched == null || patched.isEmpty()) return;
        Component c = (Component) patched.get();
        if (!isOurName(c)) stack.set(HMRegistries.BASE_NAME.get(), c);
    }

    /** True for a name Hallmarked put on an item: a generated one, or the fixed name of a unique or set piece. */
    private static boolean isOurName(@Nullable Component c) {
        if (c == null || !(c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t)) return false;
        String key = t.getKey();
        return key.startsWith("hallmarked.name.") || UNIQUES.get(key) != null || com.kragnoth.hallmarked.sets.Sets.isPieceName(key);
    }
}
