package com.developingstorm.games.sad.mapgen;

import com.developingstorm.util.RandomUtil;
import java.util.ArrayList;
import java.util.List;

/**
 * Size classes for generated continents, taken from the hand-made MedMap (continents of 138,
 * 125, 119, 117 / 91, 83, 60 / 45, 37, 32, 29, 27 hexes, plus islets of 6, 2 and 1). The same
 * classes are used on every map size, so a bigger map gets more continents, not bigger ones.
 */
public enum ContinentClass {
    LARGE(110, 140),
    MEDIUM(60, 100),
    SMALL(25, 45),
    ISLET(1, 6);

    /** One bag: MedMap's mix of 4 large, 3 medium, 5 small and 3 islets. */
    private static final ContinentClass[] BAG = {
        LARGE, LARGE, LARGE, LARGE,
        MEDIUM, MEDIUM, MEDIUM,
        SMALL, SMALL, SMALL, SMALL, SMALL,
        ISLET, ISLET, ISLET,
    };

    private final int min;
    private final int max;

    ContinentClass(int min, int max) {
        this.min = min;
        this.max = max;
    }

    public int min() {
        return min;
    }

    public int max() {
        return max;
    }

    /** A random target size within this class. */
    int randomSize() {
        return min + RandomUtil.getInt(max - min + 1);
    }

    /** The largest class whose smallest continent still fits in {@code room} hexes, or null. */
    static ContinentClass largestFitting(int room) {
        for (ContinentClass c : values()) {
            if (c.min <= room) {
                return c;
            }
        }
        return null;
    }

    /** Draws classes in MedMap's proportions: a shuffled bag, refilled when empty. */
    static final class Bag {
        private final List<ContinentClass> left = new ArrayList<>();

        ContinentClass next() {
            if (left.isEmpty()) {
                left.addAll(List.of(BAG));
                for (int i = left.size() - 1; i > 0; i--) {
                    int j = RandomUtil.getInt(i + 1);
                    ContinentClass t = left.get(i);
                    left.set(i, left.get(j));
                    left.set(j, t);
                }
            }
            return left.remove(left.size() - 1);
        }
    }
}
