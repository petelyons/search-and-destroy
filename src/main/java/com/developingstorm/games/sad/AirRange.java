package com.developingstorm.games.sad;

import com.developingstorm.games.hexboard.Location;

/**
 * How far an aircraft can fly on the fuel it has left. Each hex flown burns one fuel except a
 * step into a city, and a plane at zero fuel outside a city crashes.
 */
public final class AirRange {

    /** OK; FAR: costs more than half the fuel left; OUT_OF_RANGE: the plane would crash. */
    public enum Reach { OK, FAR, OUT_OF_RANGE }

    private AirRange() {}

    /** Fuel a straight flight from {@code from} to {@code to} burns. */
    public static int fuelCost(Game game, Location from, Location to) {
        int d = from.distance(to);
        return d > 0 && game.isCity(to) ? d - 1 : d;
    }

    public static Reach reach(Game game, Unit u, Location to) {
        if (u.getTravel() != Travel.AIR) {
            return Reach.OK;
        }
        int fuel = u.life().getFuel();
        int cost = fuelCost(game, u.getLocation(), to);
        boolean refuels = isHaven(game, u, to);
        // The last step onto a carrier may use the last of the fuel: it refuels on board
        boolean carrier = refuels && !game.isCity(to);
        if (carrier ? cost > fuel : cost >= fuel) {
            return Reach.OUT_OF_RANGE;
        }
        return !refuels && cost * 2 > fuel ? Reach.FAR : Reach.OK;
    }

    /**
     * Whether {@code u} may be ordered to {@code to}: in range, or a plane with no city or
     * carrier left in range (it is lost anyway, so it may still make its last move or attack).
     */
    public static boolean canReach(Game game, Unit u, Location to) {
        return reach(game, u, to) != Reach.OUT_OF_RANGE || isDoomed(game, u);
    }

    /** An own city, or an own carrier with room for {@code u}. */
    static boolean isHaven(Game game, Unit u, Location to) {
        City city = game.cityAtLocation(to);
        if (city != null) {
            return city.getOwner() == u.getOwner();
        }
        for (Unit o : game.unitsAtLocation(to)) {
            if (o != u && o.getOwner() == u.getOwner() && o.isCarrier() && o.canLoad(u)) {
                return true;
            }
        }
        return false;
    }

    /** A plane that can reach no own city or carrier on the fuel it has left. */
    static boolean isDoomed(Game game, Unit u) {
        if (u.getTravel() != Travel.AIR) {
            return false;
        }
        int fuel = u.life().getFuel();
        Location at = u.getLocation();
        for (City c : u.getOwner().getCities()) {
            if (fuelCost(game, at, c.getLocation()) < fuel) {
                return false;
            }
        }
        for (Unit o : u.getOwner().getUnits()) {
            if (o.isCarrier() && !o.isDead() && o.canLoad(u) && at.distance(o.getLocation()) <= fuel) {
                return false;
            }
        }
        return true;
    }
}
