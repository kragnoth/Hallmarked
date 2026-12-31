package com.kragnoth.hallmarked.compat.jei;

import com.kragnoth.hallmarked.proc.Proc;
import com.kragnoth.hallmarked.quality.Category;
import java.text.DecimalFormat;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.TooltipFlag;

/** Wording for the guide pages: stats, triggered effects, lists and percentages, in tooltip colours. */
final class GuideText {
    private GuideText() {}

    private static final DecimalFormat FMT = new DecimalFormat("#.##");

    static String number(double v) {
        return FMT.format(v);
    }

    static String percent(double fraction) {
        return FMT.format(fraction * 100) + "%";
    }

    /** "3" or "1-2". */
    static String range(int min, int max) {
        return min == max ? String.valueOf(min) : min + "-" + max;
    }

    /** "+10% Attack Speed", or "+3% to +12% Attack Damage" when it rolls; null if the attribute's mod isn't installed. */
    static Component stat(ResourceLocation attributeId, AttributeModifier.Operation op, double min, double max) {
        var holder = BuiltInRegistries.ATTRIBUTE.getHolder(attributeId);
        if (holder.isEmpty()) return null;
        var attribute = holder.get().value();
        MutableComponent value = Component.empty().append(signed(attribute, op, min));
        if (min != max) value = Component.translatable("jei.hallmarked.range", value, signed(attribute, op, max));
        ChatFormatting style = attribute.getStyle((min == 0 ? max : min) > 0);
        return value.append(" ").append(Component.translatable(attribute.getDescriptionId())).withColor(Ink.of(style));
    }

    private static Component signed(net.minecraft.world.entity.ai.attributes.Attribute a, AttributeModifier.Operation op, double v) {
        return Component.literal(v < 0 ? "-" : "+").append(a.toValueComponent(op, Math.abs(v), TooltipFlag.NORMAL));
    }

    static Component proc(Proc p) {
        boolean pct = switch (p.type()) { case LEECH, CLEAVE, REPRISAL, BACKLASH, FESTER -> true; default -> false; };
        double scale = pct ? 100 : 1;
        Component target = p.target() == null ? Component.translatable("hallmarked.target.any")
                : Component.translatableWithFallback("hallmarked.target." + p.target().location().getPath().replace('/', '.'),
                        p.target().location().getPath());
        return Component.translatable("hallmarked.proc." + p.type().id(), span(p.chanceMin() * 100, p.chanceMax() * 100),
                span(p.powerMin() * scale, p.powerMax() * scale), number(p.duration() / 20.0), target).withStyle(ChatFormatting.AQUA);
    }

    private static String span(double a, double b) {
        return a == b ? number(a) : number(a) + "-" + number(b);
    }

    static MutableComponent join(List<? extends Component> parts) {
        MutableComponent out = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) out.append(Component.literal(", "));
            out.append(parts.get(i));
        }
        return out;
    }

    static Component category(Category c) {
        return Component.translatable("jei.hallmarked.inlay.section." + c.key());
    }

    static Component categories(java.util.Collection<Category> cats) {
        return join(java.util.Arrays.stream(Category.values()).filter(cats::contains).map(GuideText::category).toList());
    }

    static Component enchantments(Map<ResourceLocation, Integer> levels) {
        return join(levels.entrySet().stream()
                .map(e -> Component.translatable("tooltip.hallmarked.inlay_enchant", e.getValue(), enchantment(e.getKey()))
                        .withColor(Ink.of(ChatFormatting.BLUE))).toList());
    }

    static Component enchantment(ResourceLocation id) {
        var level = Minecraft.getInstance().level;
        if (level != null) {
            var holder = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(id);
            if (holder.isPresent()) return holder.get().value().description();
        }
        return Component.translatable("enchantment." + id.getNamespace() + "." + id.getPath());
    }

    /** "chests/ancient_city" -> "Ancient City". */
    static String place(String table) {
        String path = table.substring(table.indexOf(':') + 1).replace("*", "");
        while (path.endsWith("/") || path.endsWith("_")) path = path.substring(0, path.length() - 1);
        String last = path.substring(path.lastIndexOf('/') + 1);
        StringBuilder out = new StringBuilder();
        for (String word : last.split("_")) {
            if (word.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }
}
