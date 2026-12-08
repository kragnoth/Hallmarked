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
 */
public record GradeData(String grade, List<Rolled> affixes, String titleFirst, String titleSecond,
                        List<Rolled> work, List<Charm> charms) {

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
            Charm.CODEC.listOf().optionalFieldOf("charms", List.of()).forGetter(GradeData::charms)
    ).apply(i, GradeData::new));

    public static final StreamCodec<ByteBuf, GradeData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, GradeData::grade,
            Rolled.STREAM_CODEC.apply(ByteBufCodecs.list()), GradeData::affixes,
            ByteBufCodecs.STRING_UTF8, GradeData::titleFirst,
            ByteBufCodecs.STRING_UTF8, GradeData::titleSecond,
            Rolled.STREAM_CODEC.apply(ByteBufCodecs.list()), GradeData::work,
            Charm.STREAM_CODEC.apply(ByteBufCodecs.list()), GradeData::charms,
            GradeData::new);

    public GradeData {
        affixes = List.copyOf(affixes);
        work = List.copyOf(work);
        charms = List.copyOf(charms);
    }

    /** A grade with no workmanship or charms (sets, uniques, forced grades). */
    public GradeData(String grade, List<Rolled> affixes, String titleFirst, String titleSecond) {
        this(grade, affixes, titleFirst, titleSecond, List.of(), List.of());
    }

    /** Same item with a different affix list: keeps title, workmanship and charms. */
    public GradeData withAffixes(List<Rolled> list) {
        return new GradeData(grade, list, titleFirst, titleSecond, work, charms);
    }

    public GradeData withWork(List<Rolled> list) {
        return new GradeData(grade, affixes, titleFirst, titleSecond, list, charms);
    }

    public GradeData withCharms(List<Charm> list) {
        return new GradeData(grade, affixes, titleFirst, titleSecond, work, list);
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
