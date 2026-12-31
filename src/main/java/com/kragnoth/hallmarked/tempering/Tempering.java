package com.kragnoth.hallmarked.tempering;

import com.kragnoth.hallmarked.Hallmarked;
import com.kragnoth.hallmarked.grade.Affix;
import com.kragnoth.hallmarked.grade.DataStore;
import com.kragnoth.hallmarked.grade.Grade;
import com.kragnoth.hallmarked.grade.GradeData;
import com.kragnoth.hallmarked.grade.Grading;
import com.kragnoth.hallmarked.quality.Equipment;
import com.kragnoth.hallmarked.registry.HMRegistries;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Occult tempering: a risk roll that may raise a piece's grade, gift a forbidden affix, or mar it, then locks it. */
public final class Tempering {
    private Tempering() {}

    /** Synced to clients together with {@link #OFFERINGS} (SyncAltarPayload) for the tooltip and JEI. */
    public static final DataStore<TemperOutcome> OUTCOMES =
            new DataStore<>("tempering", TemperOutcome::parse, TemperOutcome::name, TemperOutcome::source);
    public static final DataStore<Offering> OFFERINGS =
            new DataStore<>("offerings", Offering::parse, Offering::name, Offering::source);
    /** Empty by default. Items a pack adds here work one at a time, at the outcomes' own weights. */
    public static final TagKey<Item> CATALYSTS = TagKey.create(Registries.ITEM, Hallmarked.id("tempering_catalysts"));

    public static boolean isTempered(ItemStack stack) {
        return stack.getOrDefault(HMRegistries.TEMPERED.get(), false);
    }

    /** Graded, appraised, not a unique, and not already tempered. */
    public static boolean canTemper(ItemStack stack) {
        return Equipment.categoryOf(stack) != null && Grading.dataOf(stack) != null && !isTempered(stack)
                && !Grading.isUnappraised(stack) && Grading.uniqueOf(stack) == null;
    }

    /** Why {@link #canTemper} refuses this piece, as a lang key; null if it doesn't, or if it isn't equipment at all. */
    @Nullable
    public static String refusal(ItemStack stack) {
        if (Equipment.categoryOf(stack) == null || canTemper(stack)) return null;
        if (isTempered(stack)) return "hallmarked.tempering.refuse.tempered";
        if (Grading.dataOf(stack) == null) return "hallmarked.tempering.refuse.ungraded";
        if (Grading.isUnappraised(stack)) return "hallmarked.tempering.refuse.unappraised";
        return "hallmarked.tempering.refuse.unique";
    }

    /** Everything the altar accepts, cheapest odds first: the loaded offerings, plus the tag if a pack uses it. */
    public static List<Offering> offerings() {
        List<Offering> out = new ArrayList<>(OFFERINGS.all());
        Offering tag = new Offering("tag", "#" + CATALYSTS.location(), 1, Map.of(), new com.google.gson.JsonObject());
        if (!tag.stacks().isEmpty()) out.add(tag);
        out.sort(java.util.Comparator.comparingDouble(o -> {
            Map<TemperOutcome.Effect, Double> c = chances(o, 0);
            return c.getOrDefault(TemperOutcome.Effect.ASCEND, 0.0) + c.getOrDefault(TemperOutcome.Effect.FORBIDDEN, 0.0);
        }));
        return out;
    }

    /** The offering this stack belongs to, whatever its count; the best one it can pay for if several match. */
    @Nullable
    public static Offering offeringFor(ItemStack stack) {
        Offering found = null;
        for (Offering o : offerings()) {
            if (o.matches(stack) && (found == null || stack.getCount() >= o.count())) found = o;
        }
        return found;
    }

    /** Percent chance (0-100) of each effect for an offering; {@code bias} as in {@link Grading#temperBias}. */
    public static Map<TemperOutcome.Effect, Double> chances(Offering offering, double bias) {
        Map<TemperOutcome.Effect, Double> out = new EnumMap<>(TemperOutcome.Effect.class);
        double total = 0;
        for (TemperOutcome o : OUTCOMES.all()) {
            double w = weight(o, offering, bias);
            out.merge(o.effect(), w, Double::sum);
            total += w;
        }
        double sum = total;
        if (sum > 0) out.replaceAll((e, w) -> w / sum * 100);
        return out;
    }

    /** The odds for this very piece: its workmanship counts, and at the top grade a rise turns into a forbidden affix. */
    public static Map<TemperOutcome.Effect, Double> chances(ItemStack piece, Offering offering) {
        Map<TemperOutcome.Effect, Double> out = chances(offering, Grading.temperBias(Grading.dataOf(piece)));
        if (nextGrade(Grading.gradeOf(piece)) == null) {
            Double up = out.remove(TemperOutcome.Effect.ASCEND);
            if (up != null) out.merge(TemperOutcome.Effect.FORBIDDEN, up, Double::sum);
        }
        return out;
    }

    /** The outcomes in an order both sides agree on, so one can be sent as a number. */
    public static List<TemperOutcome> sortedOutcomes() {
        List<TemperOutcome> out = new ArrayList<>(OUTCOMES.all());
        out.sort(java.util.Comparator.comparing(TemperOutcome::name));
        return out;
    }

    /** "12.5%" */
    public static String percent(double chance) {
        return new java.text.DecimalFormat("#.#").format(chance) + "%";
    }

    /** Applies one weighted outcome in place and returns it (null if no outcomes are loaded). */
    @Nullable
    public static TemperOutcome temper(ItemStack stack, Offering offering, RandomSource random) {
        TemperOutcome outcome = pick(random, offering, Grading.temperBias(Grading.dataOf(stack)));
        if (outcome == null) return null;
        GradeData d = Grading.dataOf(stack);
        TemperOutcome.Effect effect = outcome.effect();

        if (effect == TemperOutcome.Effect.ASCEND) {
            Grade next = nextGrade(Grading.gradeOf(stack));
            if (next != null) {
                stack.set(HMRegistries.GRADE.get(), Grading.rollData(stack, next, random));
            } else {
                effect = TemperOutcome.Effect.FORBIDDEN; // already at the top: the altar gives something else
                for (TemperOutcome o : OUTCOMES.all()) {
                    if (o.effect() == effect) { outcome = o; break; }
                }
            }
        }
        if (effect == TemperOutcome.Effect.FORBIDDEN || effect == TemperOutcome.Effect.FLAW) {
            Affix.Type type = effect == TemperOutcome.Effect.FORBIDDEN ? Affix.Type.FORBIDDEN : Affix.Type.FLAW;
            Affix a = pickAffix(stack, type, random);
            GradeData cur = Grading.dataOf(stack);
            if (a != null && cur != null) {
                List<GradeData.Rolled> list = new ArrayList<>(cur.affixes());
                list.add(new GradeData.Rolled(a.name(), random.nextFloat()));
                stack.set(HMRegistries.GRADE.get(), cur.withAffixes(list));
            }
        }
        stack.set(HMRegistries.TEMPERED.get(), true);
        Grading.refreshName(stack);
        return outcome;
    }

    /** Weighted pick; {@code bias} (from workmanship) tips Ascend/Forbidden up and the flaw down, or the reverse. */
    @Nullable
    private static TemperOutcome pick(RandomSource random, Offering offering, double bias) {
        double total = 0;
        for (TemperOutcome o : OUTCOMES.all()) total += weight(o, offering, bias);
        if (total <= 0) return null;
        double pick = random.nextDouble() * total;
        for (TemperOutcome o : OUTCOMES.all()) {
            pick -= weight(o, offering, bias);
            if (pick < 0) return o;
        }
        return null;
    }

    /** An offering's odds are per effect; outcomes that share an effect split them by their own weights. */
    private static double weight(TemperOutcome o, Offering offering, double bias) {
        double w = o.weight();
        if (!offering.odds().isEmpty()) {
            double shared = 0;
            for (TemperOutcome other : OUTCOMES.all()) if (other.effect() == o.effect()) shared += other.weight();
            w = shared <= 0 ? 0 : offering.odds().getOrDefault(o.effect(), 0.0) * w / shared;
        }
        return w * biasFactor(o, bias);
    }

    private static double biasFactor(TemperOutcome o, double bias) {
        double f = switch (o.effect()) {
            case ASCEND, FORBIDDEN -> 1.0 + bias;
            case FLAW -> 1.0 - bias;
            default -> 1.0;
        };
        return Math.max(0.1, f);
    }

    /** Lowest-ranked grade above this one that can actually roll (skips weight-0 grades such as Unique). */
    @Nullable
    private static Grade nextGrade(@Nullable Grade current) {
        if (current == null) return null;
        Grade best = null;
        for (Grade g : Grading.GRADES.all()) {
            if (g.rank() <= current.rank() || g.weights().values().stream().allMatch(w -> w <= 0)) continue;
            if (best == null || g.rank() < best.rank()) best = g;
        }
        return best;
    }

    @Nullable
    private static Affix pickAffix(ItemStack stack, Affix.Type type, RandomSource random) {
        List<Affix> pool = new ArrayList<>();
        long total = 0;
        for (Affix a : Grading.AFFIXES.all()) {
            if (a.type() == type && a.weight() > 0 && Equipment.applied(a, stack) != null && a.fits(stack)) {
                pool.add(a);
                total += a.weight();
            }
        }
        if (total <= 0) return null;
        long pick = (long) (random.nextDouble() * total);
        for (Affix a : pool) {
            pick -= a.weight();
            if (pick < 0) return a;
        }
        return null;
    }
}
