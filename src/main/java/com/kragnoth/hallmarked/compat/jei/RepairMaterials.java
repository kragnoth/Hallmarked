package com.kragnoth.hallmarked.compat.jei;

import com.kragnoth.hallmarked.quality.Reforging;
import com.kragnoth.hallmarked.recipe.ReforgeMaterialRecipe;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.crafting.Ingredient;

/** "Its own repair material always works" has no recipe behind it, so these pages show it: one per material. */
final class RepairMaterials {
    private RepairMaterials() {}

    static List<ReforgeMaterialRecipe> pages() {
        Map<Set<Item>, List<ItemStack>> byMaterial = new LinkedHashMap<>();
        List<ItemStack> rest = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            if (!Reforging.isEligible(stack)) continue;
            Ingredient repair = item instanceof TieredItem t ? t.getTier().getRepairIngredient()
                    : item instanceof ArmorItem a ? a.getMaterial().value().repairIngredient().get() : Ingredient.EMPTY;
            Set<Item> materials = new LinkedHashSet<>();
            for (ItemStack m : repair.getItems()) {
                // Some mods override the check, so ask the item itself as the anvil does.
                if (item.isValidRepairItem(stack, m)) materials.add(m.getItem());
            }
            if (materials.isEmpty()) rest.add(stack);
            else byMaterial.computeIfAbsent(materials, k -> new ArrayList<>()).add(stack);
        }
        // Shields, elytra, maces and modded oddities: try every material seen so far plus the usual special ones.
        Set<Item> candidates = new LinkedHashSet<>(List.of(Items.PHANTOM_MEMBRANE, Items.BREEZE_ROD, Items.OAK_PLANKS, Items.STRING,
                Items.LEATHER, Items.IRON_INGOT, Items.GOLD_INGOT, Items.COPPER_INGOT, Items.DIAMOND, Items.NETHERITE_INGOT, Items.PRISMARINE_CRYSTALS));
        byMaterial.keySet().forEach(candidates::addAll);
        for (ItemStack stack : rest) {
            Set<Item> materials = new LinkedHashSet<>();
            for (Item c : candidates) if (stack.getItem().isValidRepairItem(stack, new ItemStack(c))) materials.add(c);
            if (!materials.isEmpty()) byMaterial.computeIfAbsent(materials, k -> new ArrayList<>()).add(stack);
        }
        List<ReforgeMaterialRecipe> out = new ArrayList<>();
        byMaterial.forEach((materials, gear) -> out.add(new ReforgeMaterialRecipe(Optional.of(Ingredient.of(gear.stream())),
                Ingredient.of(materials.toArray(new Item[0])), 1)));
        return out;
    }
}
