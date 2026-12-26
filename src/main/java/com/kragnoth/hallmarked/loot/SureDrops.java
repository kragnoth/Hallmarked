package com.kragnoth.hallmarked.loot;

import com.kragnoth.hallmarked.Hallmarked;
import com.kragnoth.hallmarked.registry.HMRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;

/**
 * Which of a mob's equipment slots are certain to drop when a player kills it (gear it picked up, or gear given a 100%
 * drop chance). Clients never learn drop chances, so the slots are synced as bits for the mob beams.
 */
@EventBusSubscriber(modid = Hallmarked.MODID)
public final class SureDrops {
    private SureDrops() {}

    /** Fires server-side on the tick after gear changes, and for all gear when a mob enters the world. */
    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof Mob mob && mob.level() instanceof ServerLevel level) update(mob, level);
    }

    public static void update(Mob mob, ServerLevel level) {
        int bits = 0;
        if (level.getGameRules().get(GameRules.MOB_DROPS)) {
            for (EquipmentSlot slot : EquipmentSlot.VALUES) {
                ItemStack stack = mob.getItemBySlot(slot);
                if (!stack.isEmpty() && mob.getDropChances().byEquipment(slot) >= 1.0F
                        && !EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) bits |= bit(slot);
            }
        }
        if (bits == mob.getExistingData(HMRegistries.SURE_DROPS).orElse(0)) return;
        if (bits == 0) mob.removeData(HMRegistries.SURE_DROPS);
        else mob.setData(HMRegistries.SURE_DROPS, bits);
    }

    public static boolean has(Mob mob, EquipmentSlot slot) {
        return (mob.getExistingData(HMRegistries.SURE_DROPS).orElse(0) & bit(slot)) != 0;
    }

    private static int bit(EquipmentSlot slot) {
        return 1 << slot.ordinal();
    }
}
