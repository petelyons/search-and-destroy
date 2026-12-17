package com.developingstorm.games.sad;

import com.developingstorm.games.sad.events.PatrolReportEvent;

/**
 * What a lookout (a human unit on patrol or sentry) can see that its owner hasn't been told about yet.
 */
public final class PatrolLookout {

    private PatrolLookout() {}

    /**
     * The nearest enemy within the patroller's vision distance that its vision type can see
     * (submarines need WATER or COMPLETE vision) and its owner hasn't reported; null if none.
     * Carried units are cargo, not sightings: the player is told about the ship carrying them.
     */
    public static Unit unreportedEnemyInSight(Game game, Unit patroller) {
        return unreportedEnemyInSight(game, patroller, false);
    }

    /** What a patrol stops for: as above, but air and sea patrols ignore land units. */
    public static Unit patrolSighting(Game game, Unit patroller) {
        return unreportedEnemyInSight(game, patroller, patroller.getTravel() != Travel.LAND);
    }

    private static Unit unreportedEnemyInSight(Game game, Unit patroller, boolean ignoreLand) {
        Player owner = patroller.getOwner();
        Type type = patroller.getType();
        int range = type.getVisionDistance();
        Unit nearest = null;
        int nearestDist = Integer.MAX_VALUE;
        for (Unit u : game.units()) {
            if (u.getOwner() == owner || u.isDead() || u.isCarried() || owner.isReported(u)
                    || (ignoreLand && u.getTravel() == Travel.LAND)) {
                continue;
            }
            int d = patroller.getLocation().distance(u.getLocation());
            if (d <= range && d < nearestDist && u.isVisible(type.getVision())) {
                nearest = u;
                nearestDist = d;
            }
        }
        return nearest;
    }

    /**
     * Tell the owner about {@code enemy}: it and anything sharing its hex (cargo, a plane over a
     * ship) count as reported, and the Reports panel gets a sighting card.
     */
    public static void reportSighting(Game game, Unit lookout, Unit enemy) {
        Player owner = lookout.getOwner();
        for (Unit u : game.unitsAtLocation(enemy.getLocation())) {
            if (u.getOwner() != owner) {
                owner.markReported(u);
            }
        }
        owner.markReported(enemy);
        game.getEventBus().publish(new PatrolReportEvent(
            PatrolReportEvent.Kind.SIGHTING, lookout, enemy, enemy.getLocation(), game.getTurn(),
            lookout.isWokenFromSentry()));
    }
}
