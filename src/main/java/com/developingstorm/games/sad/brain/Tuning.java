package com.developingstorm.games.sad.brain;

/**
 * The robot's tunable numbers, with their defaults. An {@link AIConfiguration} can override any
 * of them (JSON: a "tuning" object keyed by these names), and the {@code sweep} command of
 * {@code AITestCLI} plays a value against the default to see which works better.
 */
public enum Tuning {

    // Production
    EARLY_EXPANSION_CITIES(12, "Cities held before building anything but infantry and transports"),
    TRANSPORT_BUILD_RATIO(6, "Ports build another transport while there is less than one per this many infantry (owned or being built). Not carrying capacity"),
    INFANTRY_PER_ARMOR(2, "Infantry per armor when a city builds land units"),
    COASTAL_MIN_INFANTRY(6, "Infantry a port on a secure continent builds before ships"),
    DESTROYER_SHARE(0.075, "Fleet share a port tops destroyers up to"),
    SUBMARINE_SHARE(0.075, "Fleet share a port tops submarines up to"),
    CRUISER_SHARE(0.05, "Fleet share a port tops cruisers up to"),
    CARRIER_SHARE(0.05, "Fleet share a port tops carriers up to"),
    BATTLESHIP_SHARE(0.05, "Fleet share a port tops battleships up to"),
    EMERGENCY_THREAT_LEVEL(3.0, "Threat level at a city that switches it to emergency defense"),
    SECURE_TRANSPORTS(2, "Transports a secure continent keeps for exporting troops"),
    GARRISON_RATIO(0.5, "Garrison units per city on a secure continent"),

    // Transports
    TRANSPORT_WAIT_RADIUS(5, "Hexes out a land unit staging to a port still holds a loaded transport there"),
    MIN_EXPLORE_LANDING_SIZE(10, "Smallest unexplored continent transports land troops on to explore"),

    // Operations
    MAX_OPERATIONS(3, "Amphibious operations at once"),
    OP_GATHER_STALE_TURNS(8, "Turns an operation may spend gathering forces before it is dropped"),
    OP_STALE_TURNS(20, "Turns an operation may spend in any later phase before it is dropped"),

    // Land units
    ENGAGE_RADIUS(3, "Enemy distance at which a land unit drops its task to defend");

    private final double defaultValue;
    private final String description;

    Tuning(double defaultValue, String description) {
        this.defaultValue = defaultValue;
        this.description = description;
    }

    public double getDefault() {
        return defaultValue;
    }

    public String getDescription() {
        return description;
    }
}
