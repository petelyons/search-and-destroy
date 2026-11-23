package com.developingstorm.games.sad;

/** The orders the map's group select can give every unit in a rectangle at once. */
public enum GroupOrder {
    MOVE("Move"),
    SLEEP("Sleep"),
    WAKE("Wake"),
    SKIP("Skip turn"),
    LAND("Land");

    private final String label;

    GroupOrder(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
