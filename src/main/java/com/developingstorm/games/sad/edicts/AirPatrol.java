package com.developingstorm.games.sad.edicts;

import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.sad.AirPatrolRoute;
import com.developingstorm.games.sad.City;
import com.developingstorm.games.sad.Edict;
import com.developingstorm.games.sad.EdictType;
import com.developingstorm.games.sad.Game;
import com.developingstorm.games.sad.OrderType;
import com.developingstorm.games.sad.Player;
import com.developingstorm.games.sad.Travel;
import com.developingstorm.games.sad.Type;
import com.developingstorm.games.sad.Unit;
import com.developingstorm.games.sad.orders.Patrol;
import com.developingstorm.games.sad.util.Log;
import java.util.ArrayList;
import java.util.List;

/**
 * A city's Air Patrol: keeps up to {@link #MAX_PLANES} of its idle fighters and bombers flying
 * patrol loops over the water around it ({@link AirPatrolRoute}). Planes still out on the
 * city's patrol, or stopped to report, count toward the limit.
 */
public class AirPatrol extends Edict {

    public static final int MAX_PLANES = 2;

    public AirPatrol(Player p, City c) {
        super(p, c, EdictType.AIR_PATROL);
    }

    /** The planes on {@code city}'s patrol, including ones stopped to report. */
    public static List<Unit> patrollers(Player player, City city) {
        List<Unit> found = new ArrayList<>();
        for (Unit u : player.getUnits()) {
            if (!u.isDead() && patrolOf(u) != null && patrolOf(u).getHomeCity() == city) {
                found.add(u);
            }
        }
        return found;
    }

    private static Patrol patrolOf(Unit u) {
        if (u.getOrder() instanceof Patrol p) {
            return p;
        }
        return u.getSuspendedPatrol();
    }

    @Override
    public void execute(Game game) {
        if (this.city.getOwner() != this.player) {
            return;
        }
        List<List<Location>> routes = new ArrayList<>();
        for (Unit u : patrollers(this.player, this.city)) {
            routes.add(patrolOf(u).getWaypoints());
        }
        boolean assignedOrders = false;
        for (Unit u : unitsMatchingTravel(Travel.AIR)) {
            if (routes.size() >= MAX_PLANES) {
                break;
            }
            if (!isIdlePatrolPlane(u)) {
                continue;
            }
            List<Location> route = AirPatrolRoute.plan(game, this.city, u.getType(), routes);
            if (route == null) {
                Log.warn(u, "Air patrol: no loop fits from " + this.city.getName());
                continue;
            }
            Patrol patrol = u.newPatrolOrder(route, Patrol.PatrolMode.LOOP);
            patrol.setHomeCity(this.city);
            u.assignOrder(patrol);
            routes.add(route);
            Log.debug(u, "Air patrol from " + this.city.getName() + ": " + route);

            // If this unit was waiting for player orders, deselect it and queue for execution
            if (game.selectedUnit() == u) {
                game.deselectUnit();
                assignedOrders = true;
            }
            u.getOwner().pushPendingPlay(u);
        }
        // Wake up the game thread if we assigned orders to a unit that was waiting
        if (assignedOrders) {
            game.continueGame();
        }
    }

    private static boolean isIdlePatrolPlane(Unit u) {
        if (u.getType() != Type.FIGHTER && u.getType() != Type.BOMBER) {
            return false;
        }
        if (u.isCarried() || u.getSuspendedPatrol() != null) {
            return false;
        }
        return u.getOrder() == null || u.getOrder().getType() == OrderType.NONE;
    }

    /** The city's patrol is switched off: planes in the city stand down, the rest fly home. */
    public void release() {
        for (Unit u : patrollers(this.player, this.city)) {
            if (u.getLocation().equals(this.city.getLocation())) {
                u.assignOrder(u.newSentryOrder());
            } else {
                u.assignOrder(u.newHeadHomeOrder());
            }
        }
    }
}
