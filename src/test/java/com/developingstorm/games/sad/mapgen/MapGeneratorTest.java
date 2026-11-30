package com.developingstorm.games.sad.mapgen;

import static org.junit.jupiter.api.Assertions.*;

import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.hexboard.Location;
import com.developingstorm.util.RandomUtil;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

public class MapGeneratorTest {

    private static HexBoardMap generate(MapSize size, long seed) {
        RandomUtil.setSeed(seed);
        return MapGenerator.generate(size);
    }

    @Test
    public void sizesHaveTheAgreedDimensions() {
        assertEquals(25, MapSize.SMALL.dimension());
        assertEquals(50, MapSize.MEDIUM.dimension());
        assertEquals(75, MapSize.LARGE.dimension());
        assertEquals(100, MapSize.XLARGE.dimension());
        HexBoardMap map = generate(MapSize.LARGE, 1);
        assertEquals(75, map.getWidth());
        assertEquals(75, map.getHeight());
    }

    @Test
    public void oceanIsOneConnectedRegion() {
        for (MapSize size : MapSize.values()) {
            for (long seed = 1; seed <= 30; seed++) {
                HexBoardMap map = generate(size, seed);
                assertEquals(1, MapRegions.waterRegions(map).size(), size + " seed " + seed);
            }
        }
    }

    @Test
    public void landCanReachTheEdge() {
        int mapsWithEdgeLand = 0;
        for (MapSize size : MapSize.values()) {
            for (long seed = 1; seed <= 10; seed++) {
                HexBoardMap map = generate(size, seed);
                boolean edgeLand = false;
                for (int x = 0; x < map.getWidth() && !edgeLand; x++) {
                    for (int y = 0; y < map.getHeight() && !edgeLand; y++) {
                        Location l = Location.get(x, y);
                        edgeLand = MapRegions.isEdge(map, l) && MapRegions.isLand(map, l);
                    }
                }
                if (edgeLand) mapsWithEdgeLand++;
            }
        }
        assertTrue(mapsWithEdgeLand >= 20, "maps with land on the edge: " + mapsWithEdgeLand + " of 40");
    }

    @Test
    public void noContinentExceedsTheLargestClass() {
        for (MapSize size : MapSize.values()) {
            for (long seed = 1; seed <= 30; seed++) {
                for (Set<Location> c : MapRegions.landRegions(generate(size, seed))) {
                    assertTrue(c.size() <= ContinentClass.LARGE.max(), size + " seed " + seed + " continent of " + c.size());
                }
            }
        }
    }

    @Test
    public void mapsMixLargeMediumSmallAndIslets() {
        for (MapSize size : List.of(MapSize.MEDIUM, MapSize.LARGE, MapSize.XLARGE)) {
            for (long seed = 1; seed <= 20; seed++) {
                List<Integer> sizes = MapRegions.landRegions(generate(size, seed)).stream().map(Set::size).toList();
                String what = size + " seed " + seed + " " + sizes;
                assertTrue(sizes.stream().anyMatch(s -> s >= ContinentClass.LARGE.min()), "no large: " + what);
                assertTrue(sizes.stream().anyMatch(s -> s >= ContinentClass.MEDIUM.min() && s <= ContinentClass.MEDIUM.max()), "no medium: " + what);
                assertTrue(sizes.stream().anyMatch(s -> s >= ContinentClass.SMALL.min() && s <= ContinentClass.SMALL.max()), "no small: " + what);
                assertTrue(sizes.stream().anyMatch(s -> s <= ContinentClass.ISLET.max()), "no islet: " + what);
            }
        }
    }

    @Test
    public void largerMapsHaveMoreContinents() {
        double previous = 0;
        for (MapSize size : MapSize.values()) {
            double total = 0;
            for (long seed = 1; seed <= 10; seed++) {
                total += MapRegions.landRegions(generate(size, seed)).stream()
                    .filter(c -> c.size() >= ContinentClass.SMALL.min()).count();
            }
            double mean = total / 10;
            assertTrue(mean > previous * 1.5, size + " averages " + mean + " continents after " + previous);
            previous = mean;
        }
    }

    @Test
    public void landShareInRange() {
        for (MapSize size : MapSize.values()) {
            for (long seed = 1; seed <= 30; seed++) {
                double share = MapRegions.landShare(generate(size, seed));
                assertTrue(share >= 0.28 && share <= 0.42, size + " seed " + seed + " share " + share);
            }
        }
    }

    @Test
    public void atLeastTwoContinents() {
        for (MapSize size : MapSize.values()) {
            for (long seed = 1; seed <= 30; seed++) {
                long real = MapRegions.landRegions(generate(size, seed)).stream()
                    .filter(c -> c.size() >= ContinentClass.SMALL.min()).count();
                assertTrue(real >= 2, size + " seed " + seed);
            }
        }
    }

    @Test
    public void continentCountVaries() {
        Set<Integer> counts = new HashSet<>();
        for (long seed = 1; seed <= 20; seed++) {
            counts.add(MapRegions.landRegions(generate(MapSize.MEDIUM, seed)).size());
        }
        assertTrue(counts.size() >= 3, "continent counts seen: " + counts);
    }

    @Test
    public void sameSeedSameMap() {
        int[][] first = generate(MapSize.MEDIUM, 42).getData();
        int[][] second = generate(MapSize.MEDIUM, 42).getData();
        assertArrayEquals(first, second);
    }

    @Test
    public void xLargeIsFast() {
        RandomUtil.setSeed(7);
        long start = System.nanoTime();
        MapGenerator.generate(MapSize.XLARGE);
        long ms = (System.nanoTime() - start) / 1_000_000;
        assertTrue(ms < 1000, "took " + ms + " ms");
    }

    @Test
    public void mapSurvivesSaveAndLoad() throws Exception {
        for (MapSize size : MapSize.values()) {
            HexBoardMap map = generate(size, 3);
            StringWriter out = new StringWriter();
            map.saveMap(out);
            HexBoardMap back = HexBoardMap.loadMap(new StringReader(out.toString()));
            assertEquals(map.getWidth(), back.getWidth());
            assertEquals(map.getHeight(), back.getHeight());
            assertArrayEquals(map.getData(), back.getData(), size.toString());
        }
    }

    @Test
    public void everySmallMapStartsAGame() {
        for (long seed = 1; seed <= 50; seed++) {
            RandomUtil.setSeed(seed);
            HexBoardMap map = MapGenerator.generate(MapSize.SMALL);
            com.developingstorm.games.sad.Robot a = new com.developingstorm.games.sad.Robot("A", 1);
            a.setBrain(new com.developingstorm.games.sad.brain.RobotBrain(a));
            com.developingstorm.games.sad.Robot b = new com.developingstorm.games.sad.Robot("B", 2);
            b.setBrain(new com.developingstorm.games.sad.brain.RobotBrain(b));
            com.developingstorm.games.sad.Game game = new com.developingstorm.games.sad.Game(
                new com.developingstorm.games.sad.Player[] {a, b}, map,
                new com.developingstorm.games.sad.MockSaDBoardContext());

            long continentsWithCoastalCities = game.getBoard().getCities().stream()
                .filter(com.developingstorm.games.sad.City::isCoastal)
                .map(com.developingstorm.games.sad.City::getContinent)
                .distinct().count();
            if (continentsWithCoastalCities >= 2) {
                assertNotEquals(a.getCities().get(0).getContinent(), b.getCities().get(0).getContinent(), "seed " + seed);
            }
        }
    }
}
