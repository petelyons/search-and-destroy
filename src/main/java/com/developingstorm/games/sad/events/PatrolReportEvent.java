package com.developingstorm.games.sad.events;

import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.sad.Unit;

/**
 * A lookout stopped to report: a patrol or sentry saw an unreported enemy, or a patrol's route
 * is blocked.
 */
public class PatrolReportEvent extends AbstractGameEvent {

    public enum Kind {
        SIGHTING,
        BLOCKED,
    }

    private final Kind kind;
    private final Unit patroller;
    private final Unit enemy;
    private final Location location;
    private final int turn;
    private final boolean fromSentry;

    public PatrolReportEvent(Kind kind, Unit patroller, Unit enemy, Location location, int turn) {
        this(kind, patroller, enemy, location, turn, false);
    }

    public PatrolReportEvent(Kind kind, Unit patroller, Unit enemy, Location location, int turn,
            boolean fromSentry) {
        super(GameEventType.PATROL_REPORT);
        this.fromSentry = fromSentry;
        this.kind = kind;
        this.patroller = patroller;
        this.enemy = enemy;
        this.location = location;
        this.turn = turn;
    }

    public Kind getKind() {
        return kind;
    }

    public Unit getPatroller() {
        return patroller;
    }

    /** The enemy seen, or the enemy blocking the route; null for a route blocked by terrain. */
    public Unit getEnemy() {
        return enemy;
    }

    /** The enemy's hex for a sighting; the unreachable waypoint for a blocked route. */
    public Location getLocation() {
        return location;
    }

    public int getTurn() {
        return turn;
    }

    /** Reported by a sentry that woke, not a patrol: there is no patrol to resume. */
    public boolean isFromSentry() {
        return fromSentry;
    }
}
