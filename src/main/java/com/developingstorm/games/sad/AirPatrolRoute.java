package com.developingstorm.games.sad;

import com.developingstorm.games.hexboard.Location;
import java.util.ArrayList;
import java.util.List;

/**
 * Plans a city's air patrol loop: city, two waypoints, city. The loop fits in one tank (with a
 * hex to spare for a detour), its waypoints are over water when the city has water in range, and
 * it keeps away from the waypoints of the city's other patrols.
 */
public final class AirPatrolRoute {

    /** Fuel left over at the end of a loop, for a detour round a blocked hex. */
    static final int SPARE_FUEL = 2;
    /** Hexes around a waypoint whose water counts toward its score: a plane's vision distance. */
    private static final int WATER_RADIUS = 3;
    /** The two waypoints are at least this share of the tank apart, so the loop is a loop, not an out-and-back. */
    private static final int SPREAD_DIVISOR = 4;
    /** Points per hex between this loop's waypoints and another patrol's. */
    private static final int SEPARATION_WEIGHT = 3;

    private AirPatrolRoute() {}

    /**
     * A loop for a plane of type {@code type} from {@code city}, or null if none fits.
     *
     * @param others the routes the city's other patrols already fly
     */
    public static List<Location> plan(Game game, City city, Type type, List<List<Location>> others) {
        Location home = city.getLocation();
        int fuel = type.getFuel();
        Board board = game.getBoard();

        List<Location> water = new ArrayList<>();
        List<Location> any = new ArrayList<>();
        for (Location l : home.getRing(fuel / 2)) {
            if (l.equals(home) || game.isCity(l)) {
                continue;
            }
            any.add(l);
            if (board.isWater(l)) {
                water.add(l);
            }
        }
        List<Location> pool = water.size() >= 2 ? water : any;

        List<Location> taken = new ArrayList<>();
        for (List<Location> route : others) {
            for (Location l : route) {
                if (!game.isCity(l)) {
                    taken.add(l);
                }
            }
        }

        int n = pool.size();
        int[] out = new int[n];
        int[] score = new int[n];
        for (int i = 0; i < n; i++) {
            Location l = pool.get(i);
            out[i] = AirRange.fuelCost(game, home, l);
            score[i] = waterAround(board, l) + SEPARATION_WEIGHT * separation(l, taken, fuel / 2);
        }

        int budget = fuel - SPARE_FUEL;
        int spread = fuel / SPREAD_DIVISOR;
        Location bestA = null;
        Location bestB = null;
        int best = Integer.MIN_VALUE;
        for (int i = 0; i < n; i++) {
            Location a = pool.get(i);
            for (int j = i + 1; j < n; j++) {
                Location b = pool.get(j);
                int apart = a.distance(b);
                int cost = out[i] + apart + out[j] - 1; // b back into the city: d - 1
                if (cost >= budget || apart < spread) {
                    continue;
                }
                int s = score[i] + score[j] + cost;
                if (s > best) {
                    best = s;
                    bestA = a;
                    bestB = b;
                }
            }
        }
        if (bestA == null) {
            return null;
        }
        return List.of(home, bestA, bestB, home);
    }

    private static int waterAround(Board board, Location l) {
        int count = 0;
        for (Location n : l.getRing(WATER_RADIUS)) {
            if (board.isWater(n)) {
                count++;
            }
        }
        return count;
    }

    private static int separation(Location l, List<Location> taken, int cap) {
        int closest = cap;
        for (Location t : taken) {
            closest = Math.min(closest, l.distance(t));
        }
        return closest;
    }
}
