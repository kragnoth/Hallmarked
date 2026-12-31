package com.kragnoth.hallmarked.compat.jei;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/**
 * One page of the JEI guide: a row of items, a title and text, already wrapped to the page.
 *
 * @param inputs  slots before the arrow, each cycling through its stacks
 * @param outputs slots after the arrow; without any, no arrow is drawn
 * @param lookup  the slots answer "uses" and "recipes" lookups; otherwise they are only pictures
 */
public record GuidePage(Component title, int color, List<List<ItemStack>> inputs, List<List<ItemStack>> outputs,
                        boolean lookup, List<FormattedCharSequence> lines) {
    static final int W = 176, H = 140;
    static final int MAX_SLOTS = 8;
    private static final int TEXT_W = W - 8;

    static Builder of(Component title) {
        return new Builder(title);
    }

    int textY() {
        return (inputs.isEmpty() && outputs.isEmpty() ? 0 : 22) + 4;
    }

    static final class Builder {
        private final Component title;
        private int color = 0xFFFFE9B8;
        private boolean lookup;
        private final List<List<ItemStack>> inputs = new ArrayList<>(), outputs = new ArrayList<>();
        private final List<Component> text = new ArrayList<>();

        private Builder(Component title) {
            this.title = title;
        }

        Builder color(int argb) {
            color = argb;
            return this;
        }

        Builder lookup() {
            lookup = true;
            return this;
        }

        Builder in(List<ItemStack> stacks) {
            if (!stacks.isEmpty() && inputs.size() < MAX_SLOTS) inputs.add(stacks);
            return this;
        }

        Builder in(ItemStack stack) {
            return in(List.of(stack));
        }

        Builder out(List<ItemStack> stacks) {
            if (!stacks.isEmpty()) outputs.add(stacks);
            return this;
        }

        Builder out(ItemStack stack) {
            return out(List.of(stack));
        }

        Builder line(Component c) {
            text.add(c);
            return this;
        }

        Builder line(String key, Object... args) {
            return line(Component.translatable(key, args));
        }

        /** Adds the page, continued on as many more as the text needs. */
        void addTo(List<GuidePage> out) {
            var font = Minecraft.getInstance().font;
            List<FormattedCharSequence> all = new ArrayList<>();
            for (Component c : text) {
                List<FormattedCharSequence> wrapped = new ArrayList<>();
                List<FormattedText> parts = font.getSplitter().splitLines(c, TEXT_W, net.minecraft.network.chat.Style.EMPTY);
                for (FormattedText part : parts) wrapped.add(net.minecraft.locale.Language.getInstance().getVisualOrder(part));
                all.addAll(wrapped);
            }
            int top = inputs.isEmpty() && outputs.isEmpty() ? 4 : 26;
            int room = Math.max(1, (H - top - font.lineHeight - 2 - 3) / font.lineHeight);
            int pages = Math.max(1, (all.size() + room - 1) / room);
            for (int i = 0; i < pages; i++) {
                Component heading = pages == 1 ? title
                        : Component.empty().append(title).append(" (" + (i + 1) + "/" + pages + ")");
                out.add(new GuidePage(heading, color, inputs, outputs, lookup,
                        List.copyOf(all.subList(i * room, Math.min(all.size(), (i + 1) * room)))));
            }
        }
    }
}
