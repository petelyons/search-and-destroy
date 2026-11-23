package com.developingstorm.games.sad;

import com.developingstorm.games.hexboard.Location;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Rules for the map's group select: which units a rectangle picks up, which of them an order
 * applies to, and where a group sent to one hex ends up.
 */
public final class GroupOrders {

    /** How far from the target a converging group looks for free hexes. */
    static final int CONVERGE_RADIUS = 8;

    private GroupOrders() {}

    /** The owner's living units in {@code hexes}, minus cargo (it goes where its carrier goes). */
    public static List<Unit> selectable(Game game, Player owner, Collection<Location> hexes) {
        List<Unit> picked = new ArrayList<>();
        for (Location loc : new HashSet<>(hexes)) {
            for (Unit u : game.unitsAtLocation(loc)) {
                if (u.getOwner() == owner && !u.isDead() && !u.isCarried()) {
                    picked.add(u);
                }
            }
        }
        picked.sort(Comparator.comparingLong(u -> u.id));
        return picked;
    }

    /** How many units of each travel type, in LAND, SEA, AIR order; absent types are left out. */
    public static Map<Travel, Integer> countByTravel(List<Unit> units) {
        Map<Travel, Integer> counts = new EnumMap<>(Travel.class);
        for (Unit u : units) {
            counts.merge(u.getTravel(), 1, Integer::sum);
        }
        return counts;
    }

    public static List<Unit> ofTravel(List<Unit> units, Set<Travel> travel) {
        List<Unit> out = new ArrayList<>();
        for (Unit u : units) {
            if (travel.contains(u.getTravel())) {
                out.add(u);
            }
        }
        return out;
    }

    /** The units {@code order} means something to: Land is for aircraft aloft, Wake for sentries. */
    public static List<Unit> appliesTo(GroupOrder order, List<Unit> units) {
        List<Unit> out = new ArrayList<>();
        for (Unit u : units) {
            boolean applies;
            switch (order) {
                case LAND:
                    applies = u.getTravel() == Travel.AIR && !u.hasLanded();
                    break;
                case WAKE:
                    applies = u.inSentryMode();
                    break;
                default:
                    applies = true;
            }
            if (applies) {
                out.add(u);
            }
        }
        return out;
    }

    /**
     * Where each unit goes when the group is sent to {@code target}: nearest units first, each to
     * the closest hex it can travel on and share (an own city holds everyone; elsewhere one
     * aircraft and one surface unit per hex, never beside a foreign unit). A unit with nowhere
     * free nearby is sent to the target itself and stops where it can.
     */
    public static Map<Unit, Location> convergeTargets(Game game, List<Unit> units, Location target) {
        Board board = game.getBoard();
        Player owner = units.isEmpty() ? null : units.get(0).getOwner();
        Set<Unit> group = new HashSet<>(units);

        List<Location> candidates = new ArrayList<>();
        candidates.add(target);
        for (int r = 1; r <= CONVERGE_RADIUS; r++) {
            for (Location l : target.getRing(r)) {
                if (target.distance(l) == r && board.onBoard(l) && !candidates.contains(l)) {
                    candidates.add(l);
                }
            }
        }

        // Hex -> {surface taken, air taken}; units in the group are leaving, so don't count
        Map<Location, boolean[]> taken = new HashMap<>();
        List<Unit> order = new ArrayList<>(units);
        order.sort(Comparator.<Unit>comparingInt(u -> u.getLocation().distance(target))
            .thenComparingLong(u -> u.id));

        Map<Unit, Location> dest = new LinkedHashMap<>();
        for (Unit u : order) {
            Location chosen = target;
            for (Location l : candidates) {
                if (fits(game, board, owner, group, taken, u, l)) {
                    chosen = l;
                    break;
                }
            }
            boolean[] t = taken.computeIfAbsent(chosen, k -> new boolean[2]);
            t[u.getTravel() == Travel.AIR ? 1 : 0] = true;
            dest.put(u, chosen);
        }
        return dest;
    }

    private static boolean fits(Game game, Board board, Player owner, Set<Unit> group,
            Map<Location, boolean[]> taken, Unit u, Location l) {
        if (!board.isTravelable(u.getTravel(), l)) {
            return false;
        }
        City city = board.getCity(l);
        if (city != null) {
            return city.getOwner() == owner;
        }
        boolean air = u.getTravel() == Travel.AIR;
        boolean[] t = taken.get(l);
        if (t != null && t[air ? 1 : 0]) {
            return false;
        }
        for (Unit other : game.unitsAtLocation(l)) {
            if (group.contains(other) || other.isCarried()) {
                continue;
            }
            if (other.getOwner() != owner || (other.getTravel() == Travel.AIR) == air) {
                return false;
            }
        }
        return true;
    }
}
