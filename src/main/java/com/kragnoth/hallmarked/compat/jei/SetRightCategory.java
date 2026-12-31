package com.kragnoth.hallmarked.compat.jei;

import com.kragnoth.hallmarked.grade.Grade;
import com.kragnoth.hallmarked.grade.GradeData;
import com.kragnoth.hallmarked.grade.Grading;
import com.kragnoth.hallmarked.quality.Quality;
import com.kragnoth.hallmarked.quality.Reforging;
import com.kragnoth.hallmarked.quality.SettingRight;
import com.kragnoth.hallmarked.registry.HMRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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

/** Botched gear + a Smith's Stamp -> the same piece with nothing wrong. Found from any piece of equipment. */
public class SetRightCategory implements IRecipeCategory<SetRightCategory.Page> {
    /** The botched pieces and, at the same index, what one could come back as. */
    public record Page(List<ItemStack> botched, List<ItemStack> sound) {}

    public static final IRecipeType<Page> TYPE = IRecipeType.create(com.kragnoth.hallmarked.Hallmarked.id("set_right"), Page.class);
    private static final int W = 176, H = 124;

    private final IDrawable icon;
    private final IDrawableStatic arrow;

    public SetRightCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemStack(new ItemStack(HMRegistries.SMITHS_STAMP.get()));
        this.arrow = gui.getRecipeArrow();
    }

    /** One page for every piece that can be botched; none if a pack turned the feature off by emptying the tag. */
    static List<Page> pages() {
        if (SettingRight.materialName() == null) return List.of();
        Grade flawed = null, plain = null;
        for (Grade g : Grading.GRADES.all()) {
            if (g.flaws() > 0) flawed = flawed == null || g.rank() < flawed.rank() ? g : flawed;
            else plain = plain == null || g.rank() < plain.rank() ? g : plain;
        }
        List<ItemStack> botched = new ArrayList<>(), sound = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack base = new ItemStack(item);
            if (!Reforging.isEligible(base)) continue;
            Quality bad = null, good = null;
            for (Quality q : Reforging.pool(base)) {
                if (SettingRight.isBad(q, base)) bad = worse(q, bad);
                else if (good == null) good = q;
            }
            if (bad == null && flawed == null) continue;
            ItemStack before = base.copy(), after = base.copy();
            if (bad != null && good != null) {
                before.set(HMRegistries.QUALITY.get(), bad.name());
                after.set(HMRegistries.QUALITY.get(), good.name());
            }
            if (flawed != null) before.set(HMRegistries.GRADE.get(), new GradeData(flawed.name(), List.of(), "", ""));
            if (plain != null) after.set(HMRegistries.GRADE.get(), new GradeData(plain.name(), List.of(), "", ""));
            botched.add(before);
            sound.add(after);
        }
        return botched.isEmpty() ? List.of() : List.of(new Page(botched, sound));
    }

    private static Quality worse(Quality a, Quality b) {
        return b == null || harm(a) > harm(b) ? a : b;
    }

    private static int harm(Quality q) {
        int n = 0;
        for (Map.Entry<?, List<Quality.Mod>> e : q.sections().entrySet()) n += e.getValue().size();
        return n;
    }

    @Override public IRecipeType<Page> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("jei.hallmarked.set_right"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return W; }
    @Override public int getHeight() { return H; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder b, Page page, IFocusGroup focuses) {
        List<ItemStack> materials = new ArrayList<>();
        for (var item : BuiltInRegistries.ITEM.getTagOrEmpty(SettingRight.MATERIALS)) materials.add(new ItemStack(item, SettingRight.COST));
        var in = b.addSlot(RecipeIngredientRole.INPUT, 4, 4).addItemStacks(page.botched()).setStandardSlotBackground();
        b.addSlot(RecipeIngredientRole.INPUT, 30, 4).addItemStacks(materials).setStandardSlotBackground();
        // Not an output: "how do I make a sword" shouldn't answer "repair a bad one".
        var out = b.addSlot(RecipeIngredientRole.RENDER_ONLY, 98, 4).addItemStacks(page.sound()).setOutputSlotBackground();
        b.createFocusLink(in, out);
    }

    @Override
    public void draw(Page page, IRecipeSlotsView slots, GuiGraphicsExtractor g, double mx, double my) {
        arrow.draw(g, 62, 4);
        Font font = Minecraft.getInstance().font;
        Ink.panel(g, 24, W, H);
        int y = 28;
        for (String key : List.of("mark", "grade", "keeps", "limits")) {
            for (FormattedCharSequence line : font.split(Component.translatable("jei.hallmarked.set_right." + key), W - 8)) {
                g.text(font, line, 4, y, Ink.TEXT, false);
                y += font.lineHeight;
            }
            y += 2;
        }
    }
}
