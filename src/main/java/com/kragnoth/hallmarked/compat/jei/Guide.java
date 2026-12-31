package com.kragnoth.hallmarked.compat.jei;

import com.kragnoth.hallmarked.config.HallmarkedConfig;
import com.kragnoth.hallmarked.gamble.MountebankTrades;
import com.kragnoth.hallmarked.gamble.Parcel;
import com.kragnoth.hallmarked.grade.Affix;
import com.kragnoth.hallmarked.grade.CantripDef;
import com.kragnoth.hallmarked.grade.CharmDef;
import com.kragnoth.hallmarked.grade.Grade;
import com.kragnoth.hallmarked.grade.GradeData;
import com.kragnoth.hallmarked.grade.Grading;
import com.kragnoth.hallmarked.grade.Unique;
import com.kragnoth.hallmarked.grade.WorkStat;
import com.kragnoth.hallmarked.inlay.Inlays;
import com.kragnoth.hallmarked.quality.Category;
import com.kragnoth.hallmarked.quality.Qualities;
import com.kragnoth.hallmarked.quality.Quality;
import com.kragnoth.hallmarked.quality.SettingRight;
import com.kragnoth.hallmarked.registry.HMRegistries;
import com.kragnoth.hallmarked.sets.GearSet;
import com.kragnoth.hallmarked.sets.Sets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/** Writes the guide's pages from the loaded data, so a datapack's own marks, affixes, sets and odds are documented too. */
final class Guide {
    private Guide() {}

    static final IRecipeType<GuidePage> BASICS = type("guide"), SALVAGE = type("salvage"), MARKS = type("marks"), GRADES = type("grades"),
            AFFIXES = type("affixes"), CHARMS = type("charms"), SETS = type("sets"), UNIQUES = type("uniques"), MOUNTEBANK = type("mountebank");

    private static IRecipeType<GuidePage> type(String id) {
        return IRecipeType.create(com.kragnoth.hallmarked.Hallmarked.id(id), GuidePage.class);
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable(key, args);
    }

    // ---- How it works ----------------------------------------------------------------------------

    static List<GuidePage> basics() {
        List<GuidePage> out = new ArrayList<>();
        ItemStack anvil = new ItemStack(HMRegistries.ASSAY_ANVIL_ITEM.get()), stamp = new ItemStack(HMRegistries.SMITHS_STAMP.get());
        ItemStack sword = new ItemStack(Items.IRON_SWORD);

        topic(out, "layers", 3).in(sword).in(new ItemStack(Items.IRON_CHESTPLATE)).in(new ItemStack(Items.BOW)).addTo(out);

        ItemStack sealed = new ItemStack(Items.DIAMOND_SWORD);
        Grade hidden = best(g -> g.appraise() && !g.name().equals(Grading.UNIQUE_GRADE));
        if (hidden != null && HallmarkedConfig.APPRAISAL.get()) {
            GradeData data = new GradeData(hidden.name(), List.of(), "", "");
            sealed.set(HMRegistries.GRADE.get(), data);
            ItemStack read = sealed.copy();
            sealed.set(HMRegistries.UNAPPRAISED.get(), true);
            topic(out, "appraise", 3).in(sealed).in(anvil).out(read).addTo(out);
        }
        topic(out, "remark", 3).in(sword).in(new ItemStack(Items.IRON_INGOT)).in(anvil).out(sword).addTo(out);
        if (SettingRight.materialName() != null) topic(out, "set_right", 3).in(sword).in(stamp).in(anvil).out(sword).addTo(out);
        topic(out, "inlays", 3).in(stamp).in(sword).in(inlayMaterials()).in(new ItemStack(Items.SMITHING_TABLE)).out(sword).addTo(out);
        topic(out, "temper", 3).in(sword).in(offerings()).in(new ItemStack(HMRegistries.ASHEN_ALTAR_ITEM.get())).addTo(out);

        var work = topic(out, "workmanship", 2).in(sword);
        for (WorkStat w : Grading.WORKMANSHIP.all()) {
            for (Category c : Category.values()) {
                for (WorkStat.Mod m : w.section(c)) {
                    var attribute = m.attribute();
                    if (attribute.isEmpty()) continue;
                    Component span = m.base()
                            ? tr("jei.hallmarked.guide.workmanship.base", GuideText.percent(m.min()), GuideText.percent(m.max()),
                                    tr(attribute.get().value().getDescriptionId()))
                            : GuideText.stat(m.attributeId(), m.operation(), m.min(), m.max());
                    work.line("jei.hallmarked.section", GuideText.category(c), span);
                }
            }
        }
        work.addTo(out);
        topic(out, "odds", 3).in(new ItemStack(Items.RABBIT_FOOT)).addTo(out);
        return out;
    }

    private static GuidePage.Builder topic(List<GuidePage> out, String key, int paragraphs) {
        String base = "jei.hallmarked.guide." + key;
        GuidePage.Builder b = GuidePage.of(tr(base));
        for (int i = 1; i <= paragraphs; i++) b.line(base + "." + i);
        return b;
    }

    private static List<ItemStack> inlayMaterials() {
        List<ItemStack> out = new ArrayList<>();
        for (var inlay : Inlays.STORE.all()) inlay.material().items().map(ItemStack::new).forEach(out::add);
        return out;
    }

    private static List<ItemStack> offerings() {
        List<ItemStack> out = new ArrayList<>();
        for (var o : com.kragnoth.hallmarked.tempering.Tempering.offerings()) out.addAll(o.stacks());
        return out;
    }

    // ---- Grindstone ------------------------------------------------------------------------------

    static List<GuidePage> salvage() {
        List<GuidePage> out = new ArrayList<>();
        for (Grade g : grades()) {
            if (g.salvage() <= 0) continue;
            GuidePage.of(name(g)).color(Ink.of(g.color())).lookup()
                    .in(samples(g)).in(new ItemStack(Items.GRINDSTONE)).out(new ItemStack(HMRegistries.SMITHS_SCRAP.get(), g.salvage()))
                    .line("jei.hallmarked.salvage", g.salvage())
                    .line("jei.hallmarked.salvage.work")
                    .line("jei.hallmarked.salvage.order")
                    .addTo(out);
        }
        var inlay = Inlays.STORE.all().stream()
                .filter(i -> com.kragnoth.hallmarked.quality.Equipment.applied(i, new ItemStack(Items.DIAMOND_SWORD)) != null).findFirst();
        if (inlay.isPresent()) {
            ItemStack plain = new ItemStack(Items.DIAMOND_SWORD);
            GuidePage.of(tr("jei.hallmarked.salvage.inlays"))
                    .in(Inlays.apply(new ItemStack(HMRegistries.SMITHS_STAMP.get()), plain, inlay.get())).in(new ItemStack(Items.GRINDSTONE)).out(plain)
                    .line("jei.hallmarked.salvage.inlays.1").line("jei.hallmarked.salvage.inlays.2").addTo(out);
        }
        return out;
    }

    // ---- Marks -----------------------------------------------------------------------------------

    static List<GuidePage> marks() {
        List<GuidePage> out = new ArrayList<>();
        List<Quality> all = new ArrayList<>(Qualities.all());
        all.sort(Comparator.comparingInt(Guide::verdict).thenComparing(q -> tr(q.name()).getString()));
        for (Quality q : all) {
            int verdict = verdict(q);
            var page = GuidePage.of(tr(q.name())).color(Ink.of(q.color())).in(samples(q.sections().keySet()))
                    .line(tr("jei.hallmarked.mark." + (verdict == 0 ? "good" : verdict == 1 ? "mixed" : "bad"))
                            .copy().withStyle(verdict == 0 ? ChatFormatting.GREEN : verdict == 1 ? ChatFormatting.GOLD : ChatFormatting.RED));
            for (Category c : Category.values()) {
                section(page, c, q.section(c), m -> GuideText.stat(m.attributeId(), m.operation(), m.value(), m.value()));
            }
            page.addTo(out);
        }
        return out;
    }

    /** 0 good, 1 a trade-off, 2 bad: judged like the anvil judges it. */
    private static int verdict(Quality q) {
        boolean good = false, harm = false;
        for (var mods : q.sections().values()) {
            for (Quality.Mod m : mods) {
                if (m.attribute().isEmpty()) continue;
                ChatFormatting style = m.attribute().get().value().getStyle(m.value() > 0);
                good |= style == ChatFormatting.BLUE;
                harm |= style == ChatFormatting.RED;
            }
        }
        return !harm ? 0 : good ? 1 : 2;
    }

    // ---- Grades ----------------------------------------------------------------------------------

    static List<GuidePage> grades(List<Grade> grades) {
        List<GuidePage> out = new ArrayList<>();
        for (Grade g : grades) {
            var page = GuidePage.of(name(g)).color(Ink.of(g.color())).in(samples(g));
            boolean fixed = g.name().equals(Grading.UNIQUE_GRADE) || g.name().equals(Sets.SET_GRADE);
            if (fixed) page.line("jei.hallmarked.grade.fixed");
            else if (g.flaws() > 0) page.line("jei.hallmarked.grade.flawed", g.flaws());
            else if (g.maxAffixes() == 0) page.line("jei.hallmarked.grade.plain");
            else page.line("jei.hallmarked.grade.affixes", GuideText.range(g.minAffixes(), g.maxAffixes()),
                        GuideText.percent(g.rollMin()), GuideText.percent(g.rollMax()));
            if (!fixed) {
                page.line("jei.hallmarked.grade.odds", odds(grades, g, Grading.SOURCE_CRAFTED), odds(grades, g, Grading.SOURCE_LOOT),
                        odds(grades, g, Grading.SOURCE_MOB), odds(grades, g, "gamble"));
            }
            page.line("jei.hallmarked.grade.durability", GuideText.percent(g.durability()), g.inlaySlots());
            if (!fixed) page.line("jei.hallmarked.grade.work", 1 + Math.round(9 * g.workMin()), 1 + Math.round(9 * g.workMax()));
            if (g.charmMax() > 0 && g.charmLesser() + g.charmGreater() > 0) {
                page.line("jei.hallmarked.grade.charms", g.charmMax(), GuideText.percent(g.charmLesser()), GuideText.percent(g.charmGreater()));
            }
            if (g.cantripSlots() > 0) page.line("jei.hallmarked.grade.cantrips", g.cantripSlots());
            page.line("jei.hallmarked.grade.worth", g.salvage(), g.sell());
            if (g.appraise() && HallmarkedConfig.APPRAISAL.get()) page.line("jei.hallmarked.grade.appraise");
            page.addTo(out);
        }
        return out;
    }

    private static String odds(List<Grade> grades, Grade g, String source) {
        double total = 0;
        for (Grade o : grades) total += o.weight(source);
        return total <= 0 ? "0%" : GuideText.percent(g.weight(source) / total);
    }

    static List<Grade> grades() {
        List<Grade> out = new ArrayList<>(Grading.GRADES.all());
        out.sort(Comparator.comparingInt(Grade::rank));
        return out;
    }

    private static Grade best(java.util.function.Predicate<Grade> filter) {
        return grades().stream().filter(filter).reduce((a, b) -> b).orElse(null);
    }

    private static Component name(Grade g) {
        return tr(g.name());
    }

    // ---- Affixes ---------------------------------------------------------------------------------

    static List<GuidePage> affixes() {
        List<GuidePage> out = new ArrayList<>();
        List<Affix> all = new ArrayList<>(Grading.AFFIXES.all());
        all.sort(Comparator.comparing(Affix::type).thenComparing(a -> tr(a.name()).getString()));
        for (Affix a : all) {
            var page = GuidePage.of(tr(a.name())).color(a.type().drawback() ? Ink.BAD : a.type() == Affix.Type.FORBIDDEN ? Ink.ODD : Ink.of(ChatFormatting.BLUE))
                    .in(samples(a.sections().keySet()))
                    .line("jei.hallmarked.affix.type." + a.type().name().toLowerCase(java.util.Locale.ROOT));
            for (Category c : Category.values()) {
                section(page, c, a.section(c), m -> GuideText.stat(m.attributeId(), m.operation(), m.min(), m.max()));
                if (a.has(c) && a.section(c).isEmpty()) page.line("jei.hallmarked.affix.on", GuideText.category(c));
            }
            for (var p : a.procs()) page.line(GuideText.proc(p));
            narrowed(page, a.forTools());
            for (var f : Grading.FUSIONS.all()) {
                if (!f.parts().contains(a.name())) continue;
                String other = f.parts().get(f.parts().get(0).equals(a.name()) ? 1 : 0);
                page.line("jei.hallmarked.affix.fusion", tr(other), tr(f.name()));
            }
            page.addTo(out);
        }
        return out;
    }

    private static void narrowed(GuidePage.Builder page, List<String> forTools) {
        if (forTools.isEmpty()) return;
        page.line("jei.hallmarked.affix.for", GuideText.join(forTools.stream().map(f -> switch (f) {
            case "weapon", "digger" -> tr("jei.hallmarked.affix.for." + f);
            default -> f.startsWith("#") ? (Component) Component.literal(GuideText.place(f.substring(1)))
                    : new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(f))).getHoverName();
        }).toList()));
    }

    // ---- Charms and cantrips ---------------------------------------------------------------------

    static List<GuidePage> charms() {
        List<GuidePage> out = new ArrayList<>();
        if (HallmarkedConfig.CHARMS.get() && !Grading.CHARMS.all().isEmpty()) {
            var page = GuidePage.of(tr("tooltip.hallmarked.charms")).line("jei.hallmarked.charms.intro");
            for (CharmDef c : Grading.CHARMS.all()) {
                page.line("jei.hallmarked.charms.entry", GuideText.enchantment(c.enchantment()).copy().withStyle(ChatFormatting.AQUA),
                        c.lesserLevel(), c.greaterLevel());
            }
            page.addTo(out);
        }
        if (HallmarkedConfig.CANTRIPS.get() && !Grading.CANTRIPS.all().isEmpty()) {
            var page = GuidePage.of(tr("tooltip.hallmarked.cantrips")).line("jei.hallmarked.cantrips.intro");
            for (CantripDef c : Grading.CANTRIPS.all()) {
                Component low = GuideText.stat(c.attributeId(), c.operation(), c.value(1), c.value(4));
                if (low == null) continue;
                page.line("jei.hallmarked.cantrips.entry", tr(c.name()).copy().withStyle(ChatFormatting.GREEN), low, GuideText.categories(c.on()));
            }
            page.addTo(out);
        }
        return out;
    }

    // ---- Sets and uniques ------------------------------------------------------------------------

    static List<GuidePage> sets() {
        List<GuidePage> out = new ArrayList<>();
        var level = Minecraft.getInstance().level;
        for (GearSet set : Sets.STORE.all()) {
            var page = GuidePage.of(tr(set.name())).color(Ink.of(set.color()));
            for (GearSet.Piece piece : set.pieces()) {
                ItemStack stack = Sets.create(set, piece, level == null ? null : level.registryAccess());
                if (stack != null) page.in(stack);
            }
            for (GearSet.Bonus bonus : set.bonuses()) {
                List<Component> parts = new ArrayList<>();
                for (Affix.Mod m : bonus.modifiers()) parts.add(GuideText.stat(m.attributeId(), m.operation(), m.min(), m.max()));
                for (var e : bonus.effects()) {
                    MutableComponent n = tr(e.effect().value().getDescriptionId()).copy();
                    if (e.amplifier() > 0) n.append(" ").append(tr("enchantment.level." + (e.amplifier() + 1)));
                    parts.add(n.withColor(Ink.of(ChatFormatting.BLUE)));
                }
                for (var p : bonus.procs()) parts.add(GuideText.proc(p));
                parts.removeIf(Objects::isNull);
                if (parts.isEmpty()) continue;
                page.line("jei.hallmarked.section", bonus.perPiece() ? tr("jei.hallmarked.set.each") : tr("jei.hallmarked.set.pieces", bonus.pieces()),
                        GuideText.join(parts));
            }
            Set<String> places = new LinkedHashSet<>();
            for (var t : set.tables()) for (String table : t.tables()) places.add(GuideText.place(table));
            if (!places.isEmpty()) page.line("jei.hallmarked.set.found", String.join(", ", places));
            page.line("jei.hallmarked.set.sworn");
            page.addTo(out);
        }
        return out;
    }

    static List<GuidePage> uniques() {
        List<GuidePage> out = new ArrayList<>();
        for (Unique u : Grading.UNIQUES.all()) {
            List<ItemStack> looks = new ArrayList<>();
            for (var base : u.items().items().toList()) {
                ItemStack s = new ItemStack(base);
                s.set(HMRegistries.UNIQUE.get(), u.name());
                s.set(HMRegistries.GRADE.get(), new GradeData(Grading.UNIQUE_GRADE, List.of(), "", ""));
                Grading.refreshName(s);
                looks.add(s);
            }
            var page = GuidePage.of(tr(u.name())).color(Ink.ODD).in(looks);
            if (u.lore() != null) page.line(tr(u.lore()).copy().withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
            for (Category c : Category.values()) {
                section(page, c, u.section(c), m -> GuideText.stat(m.attributeId(), m.operation(), m.min(), m.max()));
            }
            if (!u.enchantments().isEmpty()) page.line(GuideText.enchantments(u.enchantments()));
            page.line("jei.hallmarked.unique.chance", GuideText.percent(u.chance(Grading.SOURCE_LOOT)), GuideText.percent(u.chance(Grading.SOURCE_MOB)),
                    GuideText.percent(u.chance("gamble")));
            page.addTo(out);
        }
        return out;
    }

    // ---- The Mountebank --------------------------------------------------------------------------

    static List<GuidePage> mountebank() {
        List<GuidePage> out = new ArrayList<>();
        ItemStack coffer = new ItemStack(HMRegistries.MOUNTEBANK_COFFER_ITEM.get()), token = new ItemStack(HMRegistries.MOUNTEBANK_TOKEN.get());
        topic(out, "mountebank", 3).in(coffer).in(new ItemStack(Items.VILLAGER_SPAWN_EGG)).addTo(out);

        // Prices and levels are villager_trade data; a parcel nobody sells (a datapack's quest reward, say) shows none.
        var sales = com.kragnoth.hallmarked.gamble.ParcelSale.known;
        List<Parcel> parcels = new ArrayList<>(Parcel.STORE.all());
        parcels.sort(Comparator.<Parcel>comparingInt(p -> sales.stream().filter(s -> s.parcel().equals(p.name())).mapToInt(s -> s.level()).min().orElse(9))
                .thenComparing(Parcel::name));
        for (Parcel p : parcels) {
            var sold = sales.stream().filter(s -> s.parcel().equals(p.name())).toList();
            var page = GuidePage.of(tr(p.name())).color(Ink.of(p.color())).lookup();
            if (!sold.isEmpty()) {
                var first = sold.getFirst();
                page.in(new ItemStack(first.item(), Math.max(1, Math.min(first.min(), first.item().getDefaultMaxStackSize()))));
                first.second().ifPresent(i -> page.in(new ItemStack(i, first.secondCount())));
            }
            page.out(MountebankTrades.parcelStack(p));
            for (var s : sold) {
                if (s.max() > 0) page.line("jei.hallmarked.parcel.price", GuideText.range(s.min(), s.max()), new ItemStack(s.item()).getHoverName());
                page.line("jei.hallmarked.parcel.level", tr("merchant.level." + s.level()));
            }
            if (p.setChance() >= 1) {
                page.line("jei.hallmarked.parcel.sworn");
            } else {
                page.line("jei.hallmarked.parcel.holds", GuideText.categories(p.categories()));
                if (p.luck() != 0) page.line("jei.hallmarked.parcel.luck", (p.luck() > 0 ? "+" : "") + GuideText.number(p.luck()));
                page.line("jei.hallmarked.parcel.exceptional", GuideText.percent(p.exceptionalChance()));
                page.line("jei.hallmarked.parcel.curse", GuideText.percent(p.curseChance()));
                if (p.setChance() > 0) page.line("jei.hallmarked.parcel.set", GuideText.percent(p.setChance()));
            }
            page.addTo(out);
        }

        List<ItemStack> pieces = new ArrayList<>();
        var level = Minecraft.getInstance().level;
        for (GearSet set : Sets.STORE.all()) {
            for (GearSet.Piece piece : set.pieces()) {
                ItemStack s = Sets.create(set, piece, level == null ? null : level.registryAccess());
                if (s != null) pieces.add(s);
            }
        }
        // Only the token is worth looking up here; the pieces are ordinary helmets and swords to JEI.
        GuidePage.of(tr("jei.hallmarked.trade_in")).in(pieces).in(coffer).out(token)
                .line("jei.hallmarked.trade_in.1", HallmarkedConfig.TRADE_IN.get()).line("jei.hallmarked.trade_in.2").addTo(out);

        var sell = GuidePage.of(tr("jei.hallmarked.sell")).in(samplesOfGrades()).in(coffer).out(new ItemStack(Items.EMERALD)).line("jei.hallmarked.sell.1");
        for (Grade g : grades()) if (g.sell() > 0) sell.line("jei.hallmarked.sell.entry", name(g), g.sell());
        sell.line("jei.hallmarked.sell.2").addTo(out);

        GuidePage.of(tr("jei.hallmarked.sell_scrap")).lookup().in(new ItemStack(HMRegistries.SMITHS_SCRAP.get(), 6)).out(new ItemStack(Items.EMERALD))
                .line("jei.hallmarked.sell_scrap.1").addTo(out);
        return out;
    }

    // ---- Shared ----------------------------------------------------------------------------------

    /** "Tools: +10% Attack Speed, +10% Attack Damage", or nothing when no stat applies there. */
    private static <M> void section(GuidePage.Builder page, Category c, List<M> mods, Function<M, Component> text) {
        List<Component> parts = mods.stream().map(text).filter(Objects::nonNull).toList();
        if (!parts.isEmpty()) page.line("jei.hallmarked.section", GuideText.category(c), GuideText.join(parts));
    }

    private static List<ItemStack> samples(Collection<Category> cats) {
        List<ItemStack> out = new ArrayList<>();
        for (Category c : Category.values()) {
            if (!cats.contains(c)) continue;
            for (ItemLike i : switch (c) {
                case TOOL -> List.of(Items.IRON_SWORD, Items.IRON_PICKAXE, Items.IRON_AXE);
                case BOW -> List.of(Items.BOW, Items.CROSSBOW);
                case SHIELD -> List.of(Items.SHIELD);
                case ARMOR -> List.of(Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS);
                case HELMET -> List.of(Items.IRON_HELMET);
                case CHESTPLATE -> List.of(Items.IRON_CHESTPLATE);
                case LEGGINGS -> List.of(Items.IRON_LEGGINGS);
                case BOOTS -> List.of(Items.IRON_BOOTS);
                case BAUBLE -> List.of(HMRegistries.EMERALD_RING.get(), HMRegistries.EMERALD_AMULET.get());
            }) out.add(new ItemStack(i));
        }
        return out;
    }

    private static List<ItemStack> samples(Grade g) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : samples(List.of(Category.TOOL, Category.BOW, Category.SHIELD, Category.ARMOR))) {
            s.set(HMRegistries.GRADE.get(), new GradeData(g.name(), List.of(), "", ""));
            out.add(s);
        }
        return out;
    }

    private static List<ItemStack> samplesOfGrades() {
        List<ItemStack> out = new ArrayList<>();
        for (Grade g : grades()) if (g.sell() > 0) out.add(samples(g).getFirst());
        return out;
    }
}
