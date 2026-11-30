package com.developingstorm.games.sad.mapgen;

/**
 * The map sizes a new game can be generated at.
 */
public enum MapSize {
    SMALL(25, "Small 25×25"),
    MEDIUM(50, "Medium 50×50"),
    LARGE(75, "Large 75×75"),
    XLARGE(100, "X-Large 100×100");

    private final int dimension;
    private final String label;

    MapSize(int dimension, String label) {
        this.dimension = dimension;
        this.label = label;
    }

    /** Width and height of the (square) map. */
    public int dimension() {
        return dimension;
    }

    @Override
    public String toString() {
        return label;
    }
}
