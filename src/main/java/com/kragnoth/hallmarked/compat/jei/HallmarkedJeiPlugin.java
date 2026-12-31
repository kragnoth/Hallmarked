package com.kragnoth.hallmarked.compat.jei;

import com.kragnoth.hallmarked.Hallmarked;
import com.kragnoth.hallmarked.recipe.ReforgeMaterialRecipe;
import com.kragnoth.hallmarked.registry.HMRegistries;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;

/** Discovered by JEI via the annotation; never class-loaded when JEI is absent. */
@JeiPlugin
public class HallmarkedJeiPlugin implements IModPlugin {
    public static final RecipeType<ReforgeMaterialRecipe> REFORGE =
            RecipeType.create(Hallmarked.MODID, "reforge_material", ReforgeMaterialRecipe.class);

    @Override
    public ResourceLocation getPluginUid() {
        return Hallmarked.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration reg) {
        reg.addRecipeCategories(new ReforgeCategory(reg.getJeiHelpers().getGuiHelper()));
        reg.addRecipeCategories(new InlayCategory(reg.getJeiHelpers().getGuiHelper()));
        reg.addRecipeCategories(new OfferingCategory(reg.getJeiHelpers().getGuiHelper()));
        var gui = reg.getJeiHelpers().getGuiHelper();
        reg.addRecipeCategories(new SetRightCategory(gui),
                new GuideCategory(Guide.BASICS, "jei.hallmarked.tab.guide", new ItemStack(Items.WRITABLE_BOOK), gui),
                new GuideCategory(Guide.SALVAGE, "jei.hallmarked.tab.salvage", new ItemStack(HMRegistries.SMITHS_SCRAP.get()), gui),
                new GuideCategory(Guide.MARKS, "jei.hallmarked.tab.marks", new ItemStack(Items.NAME_TAG), gui),
                new GuideCategory(Guide.GRADES, "jei.hallmarked.tab.grades", new ItemStack(Items.IRON_SWORD), gui),
                new GuideCategory(Guide.AFFIXES, "jei.hallmarked.tab.affixes", new ItemStack(Items.ENCHANTED_BOOK), gui),
                new GuideCategory(Guide.CHARMS, "jei.hallmarked.tab.charms", new ItemStack(HMRegistries.EMERALD_AMULET.get()), gui),
                new GuideCategory(Guide.SETS, "jei.hallmarked.tab.sets", new ItemStack(Items.GOLDEN_HELMET), gui),
                new GuideCategory(Guide.UNIQUES, "jei.hallmarked.tab.uniques", new ItemStack(Items.NETHER_STAR), gui),
                new GuideCategory(Guide.MOUNTEBANK, "jei.hallmarked.tab.mountebank", new ItemStack(HMRegistries.MOUNTEBANK_COFFER_ITEM.get()), gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration reg) {
        var level = Minecraft.getInstance().level;
        if (level != null) {
            List<ReforgeMaterialRecipe> recipes = level.getRecipeManager()
                    .getAllRecipesFor(HMRegistries.REFORGE_MATERIAL_TYPE.get()).stream()
                    .map(RecipeHolder::value)
                    // Specific recipes first, catch-alls last.
                    .sorted((a, b) -> Boolean.compare(a.isCatchAll(), b.isCatchAll()))
                    .toList();
            reg.addRecipes(REFORGE, java.util.stream.Stream.concat(recipes.stream(), RepairMaterials.pages().stream()).toList());
        }
        reg.addRecipes(SetRightCategory.TYPE, SetRightCategory.pages());
        reg.addRecipes(Guide.BASICS, Guide.basics());
        reg.addRecipes(Guide.SALVAGE, Guide.salvage());
        reg.addRecipes(Guide.MARKS, Guide.marks());
        reg.addRecipes(Guide.GRADES, Guide.grades(Guide.grades()));
        reg.addRecipes(Guide.AFFIXES, Guide.affixes());
        reg.addRecipes(Guide.CHARMS, Guide.charms());
        reg.addRecipes(Guide.SETS, Guide.sets());
        reg.addRecipes(Guide.UNIQUES, Guide.uniques());
        reg.addRecipes(Guide.MOUNTEBANK, Guide.mountebank());
        info(reg, "scrap", HMRegistries.SMITHS_SCRAP.get());
        info(reg, "stamp", HMRegistries.SMITHS_STAMP.get());
        info(reg, "altar", HMRegistries.ASHEN_ALTAR_ITEM.get());
        info(reg, "coffer", HMRegistries.MOUNTEBANK_COFFER_ITEM.get());
        info(reg, "token", HMRegistries.MOUNTEBANK_TOKEN.get());
        reg.addRecipes(InlayCategory.TYPE, List.copyOf(com.kragnoth.hallmarked.inlay.Inlays.STORE.all()));
        reg.addRecipes(OfferingCategory.TYPE, com.kragnoth.hallmarked.tempering.Tempering.offerings());
        reg.addIngredientInfo(new ItemStack(HMRegistries.GEARWRIGHTS_SEAL.get()), VanillaTypes.ITEM_STACK,
                Component.translatable("jei.hallmarked.seal.info"));
        reg.addIngredientInfo(new ItemStack(HMRegistries.ASSAY_ANVIL_ITEM.get()), VanillaTypes.ITEM_STACK,
                Component.translatable("jei.hallmarked.assay_anvil.info"));
        reg.addIngredientInfo(List.of(new ItemStack(HMRegistries.EMERALD_RING.get()), new ItemStack(HMRegistries.EMERALD_AMULET.get())),
                VanillaTypes.ITEM_STACK, Component.translatable("jei.hallmarked.baubles.info"));
    }

    private static void info(IRecipeRegistration reg, String key, net.minecraft.world.level.ItemLike item) {
        reg.addIngredientInfo(new ItemStack(item), VanillaTypes.ITEM_STACK, Component.translatable("jei.hallmarked." + key + ".info"));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration reg) {
        // Looking up the anvil opens the whole handbook; the other blocks open their own part of it.
        reg.addRecipeCatalyst(new ItemStack(HMRegistries.ASSAY_ANVIL_ITEM.get()), SetRightCategory.TYPE, Guide.BASICS, Guide.MARKS,
                Guide.GRADES, Guide.AFFIXES, Guide.CHARMS, Guide.SETS, Guide.UNIQUES);
        reg.addRecipeCatalyst(new ItemStack(Items.GRINDSTONE), Guide.SALVAGE);
        reg.addRecipeCatalyst(new ItemStack(HMRegistries.MOUNTEBANK_COFFER_ITEM.get()), Guide.MOUNTEBANK, Guide.SETS);
        reg.addRecipeCatalyst(new ItemStack(HMRegistries.ASSAY_ANVIL_ITEM.get()), REFORGE);
        reg.addRecipeCatalyst(new ItemStack(HMRegistries.ASHEN_ALTAR_ITEM.get()), OfferingCategory.TYPE);
        reg.addRecipeCatalyst(new ItemStack(net.minecraft.world.item.Items.SMITHING_TABLE), InlayCategory.TYPE);
    }

    /** The altar's title opens its offerings, as the arrow does in a furnace. */
    @Override
    public void registerGuiHandlers(mezz.jei.api.registration.IGuiHandlerRegistration reg) {
        reg.addRecipeClickArea(com.kragnoth.hallmarked.client.AshenAltarScreen.class, 40, 3, 96, 10, OfferingCategory.TYPE);
    }

    /** Teach JEI's smithing category about the single data-driven inlay recipe (shown generically). */
    @Override
    public void registerVanillaCategoryExtensions(mezz.jei.api.registration.IVanillaCategoryExtensionRegistration reg) {
        reg.getSmithingCategory().addExtension(com.kragnoth.hallmarked.inlay.InlayRecipe.class, new InlaySmithingExtension());
    }
}
