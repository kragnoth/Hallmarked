package com.kragnoth.hallmarked.inlay;

import com.kragnoth.hallmarked.quality.Equipment;
import com.kragnoth.hallmarked.registry.HMRegistries;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.Level;

/**
 * One smithing recipe that serves every inlay: template + equipment + material, resolved against the loaded
 * inlay data. Lives at data/hallmarked/recipe/inlay/inlay.json ({@code {"type": "hallmarked:inlay"}}); a pack can
 * remove that file to switch inlays off entirely. Runs on both sides (vanilla predicts the result client-side),
 * which is why inlay data is synced to clients.
 */
public class InlayRecipe implements SmithingRecipe {
    public static final InlayRecipe INSTANCE = new InlayRecipe();

    @Override
    public boolean matches(SmithingRecipeInput in, Level level) {
        return Inlays.find(in.template(), in.base(), in.addition()) != null;
    }

    @Override
    public ItemStack assemble(SmithingRecipeInput in) {
        Inlay inlay = Inlays.find(in.template(), in.base(), in.addition());
        return inlay == null ? ItemStack.EMPTY : Inlays.apply(in.template(), in.base(), inlay);
    }

    // 26.1.2: the smithing slots only accept items listed by some smithing recipe's ingredients (vanilla builds
    // RecipePropertySets from them when recipes load, and syncs them). The inlay data loads before recipes (see
    // CommonEvents), so these lists come from it: every template / material any inlay names, and every item that
    // counts as equipment. matches() still decides the actual pairing.

    /** One registry scan per data generation instead of one per call (property sets, JEI and slot checks ask often). */
    private record Slots(int generation,
                         java.util.Optional<net.minecraft.world.item.crafting.Ingredient> template,
                         net.minecraft.world.item.crafting.Ingredient base,
                         java.util.Optional<net.minecraft.world.item.crafting.Ingredient> addition) {}

    private static volatile Slots slots;

    private static Slots slots() {
        Slots s = slots;
        int gen = com.kragnoth.hallmarked.grade.DataStore.generation();
        if (s != null && s.generation() == gen) return s;
        java.util.List<net.minecraft.world.item.Item> templates = new java.util.ArrayList<>(),
                bases = new java.util.ArrayList<>(), additions = new java.util.ArrayList<>();
        for (net.minecraft.world.item.Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            if (item == net.minecraft.world.item.Items.AIR) continue;
            ItemStack stack = new ItemStack(item);
            if (Inlays.isTemplate(stack)) templates.add(item);
            if (Equipment.categoryOf(stack) != null) bases.add(item);
            if (Inlays.isMaterial(stack)) additions.add(item);
        }
        s = new Slots(gen, ofItems(templates),
                ofItems(bases).orElse(net.minecraft.world.item.crafting.Ingredient.of(net.minecraft.world.item.Items.BARRIER)),
                ofItems(additions));
        slots = s;
        return s;
    }

    @Override
    public java.util.Optional<net.minecraft.world.item.crafting.Ingredient> templateIngredient() {
        return slots().template();
    }

    @Override
    public net.minecraft.world.item.crafting.Ingredient baseIngredient() {
        return slots().base();
    }

    @Override
    public java.util.Optional<net.minecraft.world.item.crafting.Ingredient> additionIngredient() {
        return slots().addition();
    }

    private static java.util.Optional<net.minecraft.world.item.crafting.Ingredient> ofItems(
            java.util.List<net.minecraft.world.item.Item> list) {
        return list.isEmpty() ? java.util.Optional.empty()
                : java.util.Optional.of(net.minecraft.world.item.crafting.Ingredient.of(list.stream()));
    }

    @Override
    public net.minecraft.world.item.crafting.PlacementInfo placementInfo() {
        return net.minecraft.world.item.crafting.PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return "";
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<InlayRecipe> getSerializer() {
        return HMRegistries.INLAY_SERIALIZER.get();
    }

    /** 26.1.2: RecipeSerializer is a record of the two codecs. */
    public static final RecipeSerializer<InlayRecipe> SERIALIZER =
            new RecipeSerializer<>(MapCodec.unit(INSTANCE), StreamCodec.unit(INSTANCE));
}
