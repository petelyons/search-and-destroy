package com.developingstorm.games.sad.mapgen;

import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.hexboard.Location;
import com.developingstorm.util.RandomUtil;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Chooses city locations on any map. Cities are never closer than {@link #MIN_SPACING};
 * continents get cities in proportion to their area, each continent's first city is a port,
 * and {@link #PORT_SHARE} of all cities are ports on every map size.
 */
public final class CityPlacer {

    public static final int MIN_SPACING = 3;

    /** Continents smaller than this (in hexes) get no city. */
    public static final int MIN_CONTINENT_FOR_CITY = 4;

    /** Land hexes per city: MedMap's density (about 900 land hexes, 50 cities) on every map. */
    public static final double LAND_PER_CITY = 18;

    /** Share of cities that are ports (on the coast). */
    public static final double PORT_SHARE = 0.45;

    private CityPlacer() {}

    /** How many cities a map gets: one per {@link #LAND_PER_CITY} land hexes. */
    public static int cityCount(HexBoardMap map) {
        int land = 0;
        for (int x = 0; x < map.getWidth(); x++) {
            for (int y = 0; y < map.getHeight(); y++) {
                if (map.getData(x, y) > 0) {
                    land++;
                }
            }
        }
        return (int) Math.round(land / LAND_PER_CITY);
    }

    public static List<Location> place(HexBoardMap map, int target) {
        List<List<Location>> continents = new ArrayList<>();
        for (Set<Location> region : MapRegions.landRegions(map)) {
            if (region.size() >= MIN_CONTINENT_FOR_CITY) {
                List<Location> hexes = new ArrayList<>(region);
                hexes.sort(Comparator.comparingInt((Location l) -> l.y).thenComparingInt(l -> l.x));
                continents.add(hexes);
            }
        }
        continents.sort(Comparator.comparingInt((List<Location> c) -> c.size()).reversed());

        Placement p = new Placement();
        List<Continent> all = new ArrayList<>();
        for (List<Location> hexes : continents) {
            all.add(new Continent(map, hexes));
        }
        int[] quotas = quotas(continents, target);

        // Every continent's first city is a port
        for (int i = 0; i < all.size(); i++) {
            if (quotas[i] > 0) {
                all.get(i).placeFirst(p);
            }
        }
        // Then round-robin up to each quota, so ports and inland cities spread evenly
        boolean progress = true;
        while (progress) {
            progress = false;
            for (int i = 0; i < all.size(); i++) {
                if (all.get(i).cities < quotas[i] && all.get(i).placeNext(p)) {
                    progress = true;
                }
            }
        }
        // Quota a crowded continent couldn't use goes to any continent with room left
        progress = true;
        while (progress && p.placed.size() < target) {
            progress = false;
            for (Continent c : all) {
                if (p.placed.size() < target && c.placeNext(p)) {
                    progress = true;
                }
            }
        }
        return p.placed;
    }

    /** The cities placed so far and how many of them are ports. */
    private static final class Placement {
        final List<Location> placed = new ArrayList<>();
        int ports;

        /** Whether the next city should be a port to keep the share at {@link #PORT_SHARE}. */
        boolean wantPort() {
            return this.ports < Math.round(PORT_SHARE * (this.placed.size() + 1));
        }
    }

    /** One continent's hexes, split coastal/inland, and the cities placed on it so far. */
    private static final class Continent {
        final List<Location> coastal = new ArrayList<>();
        final List<Location> inland = new ArrayList<>();
        int cities;

        Continent(HexBoardMap map, List<Location> hexes) {
            for (Location l : hexes) {
                (MapRegions.isCoastal(map, l) ? coastal : inland).add(l);
            }
        }

        /** Coastal hexes that still leave some inland hex far enough away for another city. */
        List<Location> coastalLeavingInlandRoom() {
            List<Location> room = new ArrayList<>();
            for (Location c : coastal) {
                for (Location i : inland) {
                    if (c.distance(i) >= MIN_SPACING) {
                        room.add(c);
                        break;
                    }
                }
            }
            return room;
        }

        /** The first city: a port, leaving inland room if it can. */
        boolean placeFirst(Placement p) {
            if (tryPlace(coastalLeavingInlandRoom(), p.placed) || tryPlace(coastal, p.placed)) {
                p.ports++;
                cities++;
                return true;
            }
            return placeNext(p);
        }

        /** One more city, a port or inland as the overall share needs, else whichever fits. */
        boolean placeNext(Placement p) {
            boolean port = p.wantPort();
            boolean placedPort;
            if (tryPlace(port ? coastal : inland, p.placed)) {
                placedPort = port;
            } else if (tryPlace(port ? inland : coastal, p.placed)) {
                placedPort = !port;
            } else {
                return false;
            }
            if (placedPort) {
                p.ports++;
            }
            cities++;
            return true;
        }
    }

    /**
     * Share the target across continents by area. Every real continent gets at least one while
     * there are enough; an islet only gets what its area earns (its city would always be a port).
     */
    private static int[] quotas(List<List<Location>> continents, int target) {
        int[] quotas = new int[continents.size()];
        int total = 0;
        for (List<Location> c : continents) {
            total += c.size();
        }
        int assigned = 0;
        for (int i = 0; i < continents.size(); i++) {
            int floor = continents.get(i).size() >= ContinentClass.SMALL.min() ? 1 : 0;
            quotas[i] = Math.max(floor, (int) Math.round((double) target * continents.get(i).size() / total));
            assigned += quotas[i];
        }
        // Trim from the largest continents first, then from the smallest, until on target
        for (int i = 0; assigned > target && i < quotas.length; ) {
            if (quotas[i] > 1) {
                quotas[i]--;
                assigned--;
            } else {
                i++;
            }
        }
        for (int i = quotas.length - 1; assigned > target && i >= 0; i--) {
            assigned -= quotas[i];
            quotas[i] = 0;
        }
        return quotas;
    }

    /** Place one city at a random hex from {@code candidates} that keeps the spacing. */
    private static boolean tryPlace(List<Location> candidates, List<Location> placed) {
        List<Location> shuffled = new ArrayList<>(candidates);
        for (int i = shuffled.size() - 1; i > 0; i--) {
            int j = RandomUtil.getInt(i + 1);
            Location tmp = shuffled.get(i);
            shuffled.set(i, shuffled.get(j));
            shuffled.set(j, tmp);
        }
        for (Location l : shuffled) {
            if (spaced(l, placed)) {
                placed.add(l);
                return true;
            }
        }
        return false;
    }

    private static boolean spaced(Location l, List<Location> placed) {
        for (Location p : placed) {
            if (l.distance(p) < MIN_SPACING) {
                return false;
            }
        }
        return true;
    }
}
