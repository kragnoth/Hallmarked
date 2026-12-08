package com.kragnoth.hallmarked.grade;

import com.kragnoth.hallmarked.Hallmarked;
import com.kragnoth.hallmarked.compat.CuriosCompat;
import com.kragnoth.hallmarked.quality.Equipment;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Applies wielder cantrips to players: per cantrip group, the strongest one on anything the player is using counts, as a
 * player modifier {@code hallmarked:cantrip/<group>}. Recomputed with the bauble sync (every few ticks), so swapping gear
 * just moves the best. A piece counts only where it works: tools in the main hand, bows in either hand, shields in the
 * off hand, armor in its own slot, baubles in a Curios slot. Unappraised pieces don't count.
 */
public final class Cantrips {
    private Cantrips() {}

    private record Best(CantripDef def, int tier, double value) {}

    public static ResourceLocation id(String group) {
        return Hallmarked.id("cantrip/" + group.replaceAll("[^a-z0-9_./-]", "_"));
    }

    public static void sync(ServerPlayer player) {
        Map<String, Best> best = new HashMap<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) consider(best, player.getItemBySlot(slot), slot);
        if (Hallmarked.curiosLoaded()) for (ItemStack s : CuriosCompat.equipped(player)) consider(best, s, null);

        // Remove what no longer applies (or changed), then add the current best per group.
        for (CantripDef def : Grading.CANTRIPS.all()) {
            AttributeInstance inst = def.attribute().map(player::getAttribute).orElse(null);
            if (inst == null) continue;
            ResourceLocation id = id(def.group());
            AttributeModifier cur = inst.getModifier(id);
            Best b = best.get(def.group());
            if (cur == null) continue;
            if (b == null || !b.def().attributeId().equals(def.attributeId()) || cur.amount() != b.value() || cur.operation() != b.def().operation()) {
                inst.removeModifier(id);
            }
        }
        for (var e : best.entrySet()) {
            Best b = e.getValue();
            AttributeInstance inst = b.def().attribute().map(player::getAttribute).orElse(null);
            if (inst == null) continue;
            ResourceLocation id = id(e.getKey());
            if (inst.getModifier(id) == null) inst.addTransientModifier(new AttributeModifier(id, b.value(), b.def().operation()));
        }
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    private static void consider(Map<String, Best> best, ItemStack stack, @Nullable EquipmentSlot slot) {
        if (stack.isEmpty()) return;
        GradeData d = Grading.dataOf(stack);
        if (d == null || d.cantrips().isEmpty() || Grading.isUnappraised(stack)) return;
        for (GradeData.Charm c : d.cantrips()) {
            CantripDef def = Grading.CANTRIPS.get(c.charm());
            if (def == null) continue;
            Equipment.Applied ap = Equipment.applied(def, stack);
            if (ap == null) continue;
            boolean works = ap.slot() == null ? slot == null : slot != null && ap.slot().test(slot);
            if (!works) continue;
            double v = def.value(c.level());
            Best cur = best.get(def.group());
            if (cur == null || Math.abs(v) > Math.abs(cur.value())) best.put(def.group(), new Best(def, c.level(), v));
        }
    }
}
