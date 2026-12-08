package com.kragnoth.hallmarked.grade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Stored on the item: its grade, the affixes it rolled (with a 0..1 roll each, so values follow the
 * current affix data), and the title words for titled grades (empty when untitled).
 * Words are stored, not indices, so editing the word lists never renames existing gear.
 *
 * <p>{@code work}: the item's workmanship - one 0..1 roll per workmanship stat (its own base damage, speed, armor...),
 * set with the grade and inside the grade's band. {@code charms}: lesser/greater charms (virtual enchantment levels).
 * Both are optional on disk, so gear graded before 1.21 simply has neither.
 *
 * <p>{@code cantrips}: wielder cantrips (name, tier 1 Minor .. 4 Legendary), active while the piece is held or worn.
 * {@code material}: a cosmetic material's translation key ("Teak", "Wrought") shown in the name only (1.23).
 */
public record GradeData(String grade, List<Rolled> affixes, String titleFirst, String titleSecond,
                        List<Rolled> work, List<Charm> charms, List<Charm> cantrips, String material) {

    public record Rolled(String affix, float roll) {
        public static final Codec<Rolled> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("affix").forGetter(Rolled::affix),
                Codec.FLOAT.fieldOf("roll").forGetter(Rolled::roll)
        ).apply(i, Rolled::new));
        public static final StreamCodec<ByteBuf, Rolled> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Rolled::affix,
                ByteBufCodecs.FLOAT, Rolled::roll,
                Rolled::new);
    }

    /** A rolled charm: the charm's name and its level (1 = lesser, 2 = greater). */
    public record Charm(String charm, int level) {
        public static final Codec<Charm> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("charm").forGetter(Charm::charm),
                Codec.INT.fieldOf("level").forGetter(Charm::level)
        ).apply(i, Charm::new));
        public static final StreamCodec<ByteBuf, Charm> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Charm::charm,
                ByteBufCodecs.VAR_INT, Charm::level,
                Charm::new);

        public boolean greater() {
            return level >= 2;
        }
    }

    public static final Codec<GradeData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("grade").forGetter(GradeData::grade),
            Rolled.CODEC.listOf().optionalFieldOf("affixes", List.of()).forGetter(GradeData::affixes),
            Codec.STRING.optionalFieldOf("title_first", "").forGetter(GradeData::titleFirst),
            Codec.STRING.optionalFieldOf("title_second", "").forGetter(GradeData::titleSecond),
            Rolled.CODEC.listOf().optionalFieldOf("work", List.of()).forGetter(GradeData::work),
            Charm.CODEC.listOf().optionalFieldOf("charms", List.of()).forGetter(GradeData::charms),
            Charm.CODEC.listOf().optionalFieldOf("cantrips", List.of()).forGetter(GradeData::cantrips),
            Codec.STRING.optionalFieldOf("material", "").forGetter(GradeData::material)
    ).apply(i, GradeData::new));

    private static final StreamCodec<ByteBuf, List<Rolled>> ROLLS = Rolled.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<ByteBuf, List<Charm>> CHARMS = Charm.STREAM_CODEC.apply(ByteBufCodecs.list());
    /** Eight fields: past StreamCodec.composite's six, so by hand. */
    public static final StreamCodec<ByteBuf, GradeData> STREAM_CODEC = StreamCodec.of(
            (buf, d) -> {
                ByteBufCodecs.STRING_UTF8.encode(buf, d.grade()); ROLLS.encode(buf, d.affixes());
                ByteBufCodecs.STRING_UTF8.encode(buf, d.titleFirst()); ByteBufCodecs.STRING_UTF8.encode(buf, d.titleSecond());
                ROLLS.encode(buf, d.work()); CHARMS.encode(buf, d.charms()); CHARMS.encode(buf, d.cantrips());
                ByteBufCodecs.STRING_UTF8.encode(buf, d.material());
            },
            buf -> new GradeData(ByteBufCodecs.STRING_UTF8.decode(buf), ROLLS.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), ROLLS.decode(buf), CHARMS.decode(buf), CHARMS.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf)));

    public GradeData {
        affixes = List.copyOf(affixes);
        work = List.copyOf(work);
        charms = List.copyOf(charms);
        cantrips = List.copyOf(cantrips);
        material = material == null ? "" : material;
    }

    /** A grade with no workmanship, charms, cantrips or material (sets, uniques, forced grades). */
    public GradeData(String grade, List<Rolled> affixes, String titleFirst, String titleSecond) {
        this(grade, affixes, titleFirst, titleSecond, List.of(), List.of(), List.of(), "");
    }

    /** Same item with a different affix list: keeps title, workmanship, charms, cantrips and material. */
    public GradeData withAffixes(List<Rolled> list) {
        return new GradeData(grade, list, titleFirst, titleSecond, work, charms, cantrips, material);
    }

    public GradeData withWork(List<Rolled> list) {
        return new GradeData(grade, affixes, titleFirst, titleSecond, list, charms, cantrips, material);
    }

    public GradeData withCharms(List<Charm> list) {
        return new GradeData(grade, affixes, titleFirst, titleSecond, work, list, cantrips, material);
    }

    public GradeData withCantrips(List<Charm> list) {
        return new GradeData(grade, affixes, titleFirst, titleSecond, work, charms, list, material);
    }

    public GradeData withMaterial(String m) {
        return new GradeData(grade, affixes, titleFirst, titleSecond, work, charms, cantrips, m);
    }

    public boolean titled() {
        return !titleFirst.isEmpty() && !titleSecond.isEmpty();
    }

    /** Workmanship on the 1..10 scale players see: the average of the work rolls (0 when there are none). */
    public int workmanship() {
        if (work.isEmpty()) return 0;
        double sum = 0;
        for (Rolled r : work) sum += Math.max(0f, Math.min(1f, r.roll()));
        return 1 + (int) Math.round(9 * sum / work.size());
    }
}
