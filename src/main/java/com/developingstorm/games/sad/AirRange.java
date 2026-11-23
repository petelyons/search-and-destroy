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
        if (cost >= fuel) {
            return Reach.OUT_OF_RANGE;
        }
        City city = game.cityAtLocation(to);
        boolean refuels = city != null && city.getOwner() == u.getOwner();
        return !refuels && cost * 2 > fuel ? Reach.FAR : Reach.OK;
    }

    public static boolean canReach(Game game, Unit u, Location to) {
        return reach(game, u, to) != Reach.OUT_OF_RANGE;
    }
}
