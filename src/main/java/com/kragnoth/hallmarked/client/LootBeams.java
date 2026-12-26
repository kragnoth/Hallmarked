package com.kragnoth.hallmarked.client;

import com.kragnoth.hallmarked.Hallmarked;
import com.kragnoth.hallmarked.config.HallmarkedClientConfig;
import com.kragnoth.hallmarked.grade.Grade;
import com.kragnoth.hallmarked.grade.Grading;
import com.kragnoth.hallmarked.grade.Marks;
import com.kragnoth.hallmarked.loot.SureDrops;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.minecraft.util.TriState;
import org.jspecify.annotations.Nullable;

/**
 * Diablo-style loot beams and champion titles, entirely client-side. Mob equipment and item components are already
 * synced, so the client works out the best grade itself: no packets, and no custom name on the mob (a real custom
 * name would make it persistent and never despawn).
 */
@EventBusSubscriber(modid = Hallmarked.MODID, value = Dist.CLIENT)
public final class LootBeams {
    private LootBeams() {}

    /** Best-ranked grade among a mob's equipment that has beam or champion flags; also returns that stack. */
    private record Best(Grade grade, ItemStack stack) {}

    @Nullable
    private static Best best(Entity e) {
        if (e instanceof ItemEntity item) {
            Grade g = Grading.gradeOf(item.getItem());
            return g != null && g.beam() ? new Best(g, item.getItem()) : null;
        }
        if (e instanceof Mob mob) {
            Best best = null;
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack s = mob.getItemBySlot(slot);
                if (s.isEmpty()) continue;
                Grade g = Grading.gradeOf(s);
                if (g == null || !(g.beam() || g.champion())) continue;
                if (best == null || g.rank() > best.grade().rank()) best = new Best(g, s);
            }
            return best;
        }
        return null;
    }

    /** A mob's beam promises loot: only gear that is certain to drop and has no downside counts. */
    @Nullable
    private static Best bestSureDrop(Mob mob) {
        Best best = null;
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            if (!SureDrops.has(mob, slot)) continue;
            ItemStack s = mob.getItemBySlot(slot);
            Grade g = Grading.gradeOf(s);
            if (g == null || !g.beam() || best != null && g.rank() <= best.grade().rank() || !Marks.allUpside(s)) continue;
            best = new Best(g, s);
        }
        return best;
    }

    private static int rgb(Grade g) {
        Integer c = g.color().getColor();
        return c == null ? 0xFFFFFF : c;
    }

    /**
     * 26.1.2: drawn from SubmitCustomGeometryEvent (the level render stages no longer hand out buffers) through
     * BeaconRenderer.submitBeaconBeam. The event has no frustum, so beams are only limited by the beam range.
     */
    @SubscribeEvent
    public static void onSubmitGeometry(net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent event) {
        boolean items = HallmarkedClientConfig.ITEM_BEAMS.get(), mobs = HallmarkedClientConfig.MOB_BEAMS.get();
        if (!items && !mobs) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        double range = HallmarkedClientConfig.BEAM_RANGE.get();
        double rangeSq = range * range;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        long time = mc.level.getGameTime();
        PoseStack pose = event.getPoseStack();
        var collector = event.getSubmitNodeCollector();

        for (Entity e : mc.level.entitiesForRendering()) {
            boolean isItem = e instanceof ItemEntity;
            if (isItem ? !items : !(mobs && e instanceof Mob)) continue;
            if (e.distanceToSqr(cam) > rangeSq) continue;
            Best b = isItem ? best(e) : bestSureDrop((Mob) e);
            if (b == null || !b.grade().beam()) continue;

            Vec3 p = e.getPosition(partial);
            pose.pushPose();
            pose.translate(p.x - cam.x - 0.5, p.y - cam.y, p.z - cam.z - 0.5);
            int height = isItem ? 3 : 6;
            float core = isItem ? 0.06F : 0.09F;
            BeaconRenderer.submitBeaconBeam(pose, collector, BeaconRenderer.BEAM_LOCATION, 1.0F, partial + time % 40,
                    0, height, 0xFF000000 | rgb(b.grade()), core, core + 0.04F);
            pose.popPose();
        }
    }

    /** "Zombie, Bearer of Grim Ledger" in the grade colour, always shown like a champion's name. */
    @SubscribeEvent
    public static void onNameTag(RenderNameTagEvent.CanRender event) {
        if (!HallmarkedClientConfig.MOB_TITLES.get() || !(event.getEntity() instanceof Mob mob) || mob.hasCustomName()) return;
        Best b = best(mob);
        if (b == null || !b.grade().champion()) return;
        event.setContent(Component.translatable("hallmarked.mob.bearer", mob.getType().getDescription(), b.stack().getHoverName())
                .withStyle(b.grade().color()));
        event.setCanRender(TriState.TRUE);
    }
}
