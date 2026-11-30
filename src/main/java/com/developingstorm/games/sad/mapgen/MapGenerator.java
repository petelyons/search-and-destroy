package com.developingstorm.games.sad.mapgen;

import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.hexboard.Location;
import com.developingstorm.util.RandomUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Generates a land/water map: separate continents in one connected ocean, with no lakes.
 * Continents come in the {@link ContinentClass} sizes on every map size, mixed in MedMap's
 * proportions, so a bigger map has more continents rather than bigger ones. Land may reach the
 * edges and corners. All randomness comes from {@link RandomUtil}, so a seed reproduces a map.
 */
public final class MapGenerator {

    static final int MAX_ATTEMPTS = 20;
    static final double MIN_LAND = 0.30;
    static final double MAX_LAND = 0.40;

    /** A map is accepted if its land share lands in this wider band. */
    private static final double ACCEPT_MIN_LAND = 0.28;
    private static final double ACCEPT_MAX_LAND = 0.42;

    /** Give up adding continents after this many seeds in a row find no room. */
    private static final int MAX_SEED_FAILURES = 30;

    private static final int WATER = 0;
    private static final int LAND = 1;

    private MapGenerator() {}

    public static HexBoardMap generate(MapSize size) {
        HexBoardMap map = null;
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            map = attempt(size);
            double share = MapRegions.landShare(map);
            if (realContinents(map) >= 2 && share >= ACCEPT_MIN_LAND && share <= ACCEPT_MAX_LAND) {
                return map;
            }
        }
        return map;
    }

    private static long realContinents(HexBoardMap map) {
        return MapRegions.landRegions(map).stream()
            .filter(c -> c.size() >= ContinentClass.SMALL.min())
            .count();
    }

    private static HexBoardMap attempt(MapSize size) {
        int n = size.dimension();
        HexBoardMap map = new HexBoardMap(n, n);
        int[][] owner = new int[n][n]; // continent id, 0 for water

        double landTarget = MIN_LAND + (MAX_LAND - MIN_LAND) * RandomUtil.getInt(1001) / 1000.0;
        int targetCells = (int) Math.round(landTarget * n * n);

        // Add continents one at a time, each grown to a size drawn from its class, until the
        // land target is met. The last ones are fitted to the land that is left.
        ContinentClass.Bag bag = new ContinentClass.Bag();
        int land = 0;
        int id = 0;
        int failures = 0;
        while (land < targetCells && failures < MAX_SEED_FAILURES) {
            int room = targetCells - land;
            ContinentClass cls = bag.next();
            if (cls.min() > room) {
                cls = ContinentClass.largestFitting(room);
            }
            int want = Math.min(cls.randomSize(), room);
            Location seed = randomSeed(map, owner);
            if (seed == null) {
                failures++;
                continue;
            }
            failures = 0;
            land += grow(map, owner, seed, ++id, want);
        }

        fillLakes(map); // growth never encloses water; this is a safety net
        return map;
    }

    /** Grow continent {@code id} from {@code seed} to {@code want} hexes, or until boxed in. Returns its size. */
    private static int grow(HexBoardMap map, int[][] owner, Location seed, int id, int want) {
        setLand(map, owner, seed, id);
        int size = 1;
        List<Location> frontier = new ArrayList<>(seed.getRing(1));
        while (size < want && !frontier.isEmpty()) {
            Location cand = frontier.remove(RandomUtil.getInt(frontier.size()));
            if (canGrowInto(map, owner, cand, id)) {
                setLand(map, owner, cand, id);
                size++;
                frontier.addAll(cand.getRing(1));
            }
        }
        return size;
    }

    /** Turn every body of water except the largest into land, leaving one connected ocean. */
    private static void fillLakes(HexBoardMap map) {
        List<Set<Location>> water = MapRegions.waterRegions(map);
        Set<Location> ocean = null;
        for (Set<Location> region : water) {
            if (ocean == null || region.size() > ocean.size()) {
                ocean = region;
            }
        }
        int[][] data = map.getData();
        for (Set<Location> region : water) {
            if (region != ocean) {
                for (Location l : region) {
                    data[l.x][l.y] = LAND;
                }
            }
        }
    }

    private static Location randomSeed(HexBoardMap map, int[][] owner) {
        for (int tries = 0; tries < 200; tries++) {
            Location l = Location.get(RandomUtil.getInt(map.getWidth()), RandomUtil.getInt(map.getHeight()));
            if (canGrowInto(map, owner, l, -1)) {
                return l;
            }
        }
        return null;
    }

    /**
     * Water, not touching another continent (continents stay at least one hex apart), and not
     * cutting the ocean in two (so no lake ever forms).
     */
    private static boolean canGrowInto(HexBoardMap map, int[][] owner, Location l, int id) {
        if (owner[l.x][l.y] != 0) {
            return false;
        }
        for (Location n : l.getRing(1)) {
            int o = owner[n.x][n.y];
            if (o != 0 && o != id) {
                return false;
            }
        }
        return keepsOceanConnected(map, l);
    }

    /**
     * True when the water around {@code l} is one connected arc. Then any water route through
     * {@code l} can go round it instead, so turning {@code l} to land cannot split the ocean.
     */
    static boolean keepsOceanConnected(HexBoardMap map, Location l) {
        List<Location> water = new ArrayList<>();
        for (Location n : l.getRing(1)) {
            if (!MapRegions.isLand(map, n)) {
                water.add(n);
            }
        }
        if (water.isEmpty()) {
            return true;
        }
        List<Location> reached = new ArrayList<>();
        reached.add(water.remove(0));
        for (int i = 0; i < reached.size(); i++) {
            Location cur = reached.get(i);
            for (int j = water.size() - 1; j >= 0; j--) {
                if (cur.distance(water.get(j)) == 1) {
                    reached.add(water.remove(j));
                }
            }
        }
        return water.isEmpty();
    }

    private static void setLand(HexBoardMap map, int[][] owner, Location l, int id) {
        map.getData()[l.x][l.y] = LAND;
        owner[l.x][l.y] = id;
    }
}
