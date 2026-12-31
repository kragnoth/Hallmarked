package com.kragnoth.hallmarked.client;

import com.kragnoth.hallmarked.tempering.Offering;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * How the altar's offerings lie on its cloth: a row that closes up as packs add more, then a heap two deep, and past
 * {@link #MAX} a random handful. Shared by the screen and the block.
 */
final class OfferingPile {
    private OfferingPile() {}

    static final int MAX = 12;
    private static final int ROW = 7;
    /** The back layer starts this far along, clear of the screen's slots. */
    private static final float CLEAR = 0.38F;

    /** One item: {@code x} from 0 (left) to 1 (right), in the raised back layer or not, tilted by {@code turn} degrees. */
    record Spot(Offering offering, float x, boolean back, float turn) {}

    /** The offerings to show, cheapest odds first; which ones is up to {@code seed} when there are too many. */
    static List<Offering> pick(List<Offering> all, long seed) {
        if (all.size() <= MAX) return all;
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) order.add(i);
        Collections.shuffle(order, new Random(seed));
        return order.subList(0, MAX).stream().sorted().map(all::get).toList();
    }

    /** In drawing order: the back layer first, so later ones lie on top. */
    static List<Spot> lay(List<Offering> shown) {
        int n = shown.size(), back = n <= ROW ? 0 : (n - 4) / 2, front = n - back;
        int gap = (int) Math.ceil(CLEAR * front); // the back layer peeks out of the gaps in the front one
        List<Spot> out = new ArrayList<>();
        for (int i = 0; i < back; i++) out.add(new Spot(shown.get(front + i), (gap + i) / (float) front, true, turn(front + i)));
        for (int i = 0; i < front; i++) out.add(new Spot(shown.get(i), (i + 0.5F) / front, false, back == 0 ? 0 : turn(i)));
        return out;
    }

    private static float turn(int i) {
        return (i * 53 % 7 - 3) * 6F;
    }
}
