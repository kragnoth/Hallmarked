package com.kragnoth.hallmarked.compat.jei;

import com.kragnoth.hallmarked.quality.Equipment;
import com.kragnoth.hallmarked.registry.HMRegistries;
import com.kragnoth.hallmarked.tempering.Offering;
import com.kragnoth.hallmarked.tempering.TemperOutcome;
import com.kragnoth.hallmarked.tempering.Tempering;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** One page per Ashen Altar offering: what goes on the altar, the odds it buys, and that a piece gets one try. */
public class OfferingCategory implements IRecipeCategory<Offering> {
    public static final IRecipeType<Offering> TYPE = IRecipeType.create(com.kragnoth.hallmarked.Hallmarked.id("offering"), Offering.class);
    private static final int W = 176, H = 124;
    private static final int TEXT_X = 4, TEXT_W = W - 8;

    private final IDrawable icon;
    private final IDrawableStatic arrow;

    public OfferingCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemStack(new ItemStack(HMRegistries.ASHEN_ALTAR_ITEM.get()));
        this.arrow = gui.getRecipeArrow();
    }

    @Override public IRecipeType<Offering> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("block.hallmarked.ashen_altar"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return W; }
    @Override public int getHeight() { return H; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder b, Offering offering, IFocusGroup focuses) {
        List<ItemStack> equipment = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack s = new ItemStack(item);
            if (Equipment.categoryOf(s) != null) equipment.add(s);
        }
        b.addSlot(RecipeIngredientRole.INPUT, 22, 4).addItemStacks(equipment).setStandardSlotBackground();
        b.addSlot(RecipeIngredientRole.INPUT, 48, 4).addItemStacks(offering.stacks()).setStandardSlotBackground();
        b.addSlot(RecipeIngredientRole.RENDER_ONLY, 116, 4).add(new ItemStack(HMRegistries.ASHEN_ALTAR_ITEM.get()));
    }

    @Override
    public void draw(Offering offering, IRecipeSlotsView slots, GuiGraphicsExtractor g, double mx, double my) {
        arrow.draw(g, 78, 4);
        Font font = Minecraft.getInstance().font;
        Ink.panel(g, 24, W, H);
        int y = text(g, font, Component.translatable("jei.hallmarked.offering.use"), 28, Ink.TEXT) + 3;
        var chances = Tempering.chances(offering, 0);
        for (TemperOutcome.Effect effect : TemperOutcome.Effect.values()) {
            double chance = chances.getOrDefault(effect, 0.0);
            if (chance <= 0) continue;
            y = text(g, font, Component.translatable("jei.hallmarked.offering." + effect.key(), Tempering.percent(chance)), y, color(effect));
        }
        text(g, font, Component.translatable("jei.hallmarked.offering.once"), y + 3, Ink.SOFT);
    }

    private static int text(GuiGraphicsExtractor g, Font font, Component text, int y, int color) {
        for (FormattedCharSequence line : font.split(text, TEXT_W)) {
            g.text(font, line, TEXT_X, y, color, false);
            y += font.lineHeight;
        }
        return y;
    }

    private static int color(TemperOutcome.Effect effect) {
        return switch (effect) {
            case ASCEND -> Ink.GOOD;
            case FORBIDDEN -> Ink.ODD;
            case FLAW -> Ink.BAD;
            case NOTHING -> Ink.SOFT;
        };
    }
}
