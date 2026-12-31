package com.kragnoth.hallmarked.compat.jei;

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
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** A tab of {@link GuidePage}s. All of Hallmarked's reference tabs are one of these with different pages. */
public class GuideCategory implements IRecipeCategory<GuidePage> {
    private static final int SLOT = 20, ARROW_W = 26;

    private final IRecipeType<GuidePage> type;
    private final Component title;
    private final IDrawable icon;
    private final IDrawableStatic arrow;

    public GuideCategory(IRecipeType<GuidePage> type, String titleKey, ItemStack icon, IGuiHelper gui) {
        this.type = type;
        this.title = Component.translatable(titleKey);
        this.icon = gui.createDrawableItemStack(icon);
        this.arrow = gui.getRecipeArrow();
    }

    @Override public IRecipeType<GuidePage> getRecipeType() { return type; }
    @Override public Component getTitle() { return title; }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return GuidePage.W; }
    @Override public int getHeight() { return GuidePage.H; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder b, GuidePage page, IFocusGroup focuses) {
        int x = 2;
        for (List<ItemStack> in : page.inputs()) {
            b.addSlot(page.lookup() ? RecipeIngredientRole.INPUT : RecipeIngredientRole.RENDER_ONLY, x, 3)
                    .addItemStacks(in).setStandardSlotBackground();
            x += SLOT;
        }
        x += ARROW_W + 6;
        for (List<ItemStack> out : page.outputs()) {
            b.addSlot(page.lookup() ? RecipeIngredientRole.OUTPUT : RecipeIngredientRole.RENDER_ONLY, x, 3)
                    .addItemStacks(out).setStandardSlotBackground();
            x += SLOT;
        }
    }

    @Override
    public void draw(GuidePage page, IRecipeSlotsView slots, GuiGraphicsExtractor g, double mx, double my) {
        if (!page.outputs().isEmpty()) arrow.draw(g, 2 + page.inputs().size() * SLOT + 2, 3);
        var font = Minecraft.getInstance().font;
        int y = page.textY();
        Ink.panel(g, y - 4, GuidePage.W, GuidePage.H);
        g.text(font, page.title(), 4, y, page.color(), false);
        y += font.lineHeight + 2;
        for (FormattedCharSequence line : page.lines()) {
            g.text(font, line, 4, y, Ink.TEXT, false);
            y += font.lineHeight;
        }
    }
}
