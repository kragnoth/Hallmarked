package com.kragnoth.hallmarked.compat.jei;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Text on JEI pages sits on a panel of our own, in tooltip colours. JEI's background is light by default but dark with
 * many resource packs, and no text colour reads on both.
 */
final class Ink {
    private Ink() {}

    static final int TEXT = 0xFFE4DCCB, SOFT = 0xFFB8B0A0, GOOD = 0xFF7BD67B, BAD = 0xFFFF7B7B, ODD = 0xFFD58CFF;
    private static final int PANEL = 0xF01E1A17, EDGE = 0xFF5A4632;

    /** The panel, from {@code top} to the bottom of a page of this size. */
    static void panel(GuiGraphicsExtractor g, int top, int width, int height) {
        g.fill(0, top, width, height, EDGE);
        g.fill(1, top + 1, width - 1, height - 1, PANEL);
    }

    /** A name's own colour, lightened until it reads on the panel. */
    static int of(ChatFormatting color) {
        Integer rgb = color.getColor();
        return rgb == null ? TEXT : of(rgb);
    }

    static int of(int rgb) {
        double r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        double light = 0.3 * r + 0.59 * g + 0.11 * b;
        double mix = light >= 150 ? 0 : (150 - light) / (255 - light);
        return 0xFF000000 | (int) (r + (255 - r) * mix) << 16 | (int) (g + (255 - g) * mix) << 8 | (int) (b + (255 - b) * mix);
    }
}
