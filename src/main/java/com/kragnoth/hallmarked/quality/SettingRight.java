package com.kragnoth.hallmarked.quality;

import com.kragnoth.hallmarked.Hallmarked;
import com.kragnoth.hallmarked.grade.Grade;
import com.kragnoth.hallmarked.grade.Grading;
import com.kragnoth.hallmarked.registry.HMRegistries;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Setting a botched piece right at the Assay Anvil: one item from {@code hallmarked:sets_right} (a Smith's Stamp)
 * replaces a mark that does nothing but harm, and a flawed (Shoddy) grade, whatever the piece is made of. It never
 * leaves either behind, and does nothing to a piece with nothing wrong, so it can't be used to chase a better roll.
 */
public final class SettingRight {
    private SettingRight() {}

    public static final TagKey<Item> MATERIALS = TagKey.create(Registries.ITEM, Hallmarked.id("sets_right"));
    public static final int COST = 1;

    /** A mark that only harms this piece. Judged by its stats, so datapack marks count too; trade-offs don't. */
    public static boolean isBad(Quality q, ItemStack stack) {
        Equipment.Applied at = Equipment.applied(q, stack);
        return at != null && isBad(q.section(at.section()));
    }

    /** True if at least one of the modifiers hurts and none helps. */
    public static boolean isBad(List<Quality.Mod> mods) {
        boolean harm = false;
        for (Quality.Mod m : mods) {
            var attribute = m.attribute();
            if (attribute.isEmpty() || m.value() == 0) continue;
            // The attribute knows which direction is good for the player (more burning time isn't).
            ChatFormatting style = attribute.get().value().getStyle(m.value() > 0);
            if (style == ChatFormatting.BLUE) return false;
            if (style == ChatFormatting.RED) harm = true;
        }
        return harm;
    }

    /** The piece's mark only harms it, and there is a better one to give it. */
    public static boolean hasBadMark(ItemStack stack) {
        Quality q = Reforging.qualityOf(stack);
        return q != null && isBad(q, stack) && Reforging.rollable(stack).stream().anyMatch(o -> o.weight() > 0 && !isBad(o, stack));
    }

    /** The piece's grade comes with a flaw (Shoddy). */
    public static boolean hasBadGrade(ItemStack stack) {
        Grade g = Grading.gradeOf(stack);
        return g != null && g.flaws() > 0;
    }

    /** Something is wrong that the anvil can put right. Tempered pieces are locked; unread ones are appraised first. */
    public static boolean needed(ItemStack stack) {
        return !stack.isEmpty() && Reforging.isEligible(stack) && !stack.getOrDefault(HMRegistries.TEMPERED.get(), false)
                && !Grading.isUnappraised(stack) && (hasBadGrade(stack) || hasBadMark(stack));
    }

    public static boolean canSetRight(ItemStack stack, ItemStack material) {
        return material.is(MATERIALS) && material.getCount() >= COST && needed(stack);
    }

    /** A new mark that isn't a bad one, or null if there is none to give. */
    @Nullable
    public static Quality rollMark(ItemStack stack, RandomSource random) {
        return Reforging.pick(Reforging.rollable(stack).stream().filter(q -> !isBad(q, stack)).toList(), random);
    }

    /** What to put in the anvil, for texts: the first item in the tag, or null if a pack emptied it. */
    @Nullable
    public static Component materialName() {
        for (var item : BuiltInRegistries.ITEM.getTagOrEmpty(MATERIALS)) return new ItemStack(item).getHoverName();
        return null;
    }
}
