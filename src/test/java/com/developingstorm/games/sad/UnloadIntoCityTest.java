package com.developingstorm.games.sad;

import static org.junit.jupiter.api.Assertions.*;

import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.hexboard.LocationMap;
import com.developingstorm.util.RandomUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unloading a transport puts its cargo straight onto the shore. A city that is not the
 * unloader's own has to be taken by attacking it, so unloading must never drop a unit into one:
 * that is how robot infantry ended up sitting inside a city the human had captured.
 */
public class UnloadIntoCityTest {

    private Game game;
    private Player human;
    private Robot robot;
    private City city;
    private Location sea;

    @BeforeEach
    public void setUp() {
        RandomUtil.setSeed(20261129L);
        LocationMap.init(50, 50);
        HexBoardMap map = HexBoardMap.loadMapAsResource(getClass(), "MedMap.sdm");
        human = new Player("Human", 1);
        robot = new Robot("Robot", 2);
        robot.setBrain(new com.developingstorm.games.sad.brain.RobotBrain(robot));
        game = new Game(new Player[] {human, robot}, map, new MockSaDBoardContext());
        for (City c : game.getBoard().getCities()) {
            if (c.getOwner() != null) continue; // not a starting city
            for (Location l : c.getLocation().getRing(1)) {
                if (game.getBoard().onBoard(l) && game.getBoard().isWater(l) && game.unitsAtLocation(l).isEmpty()) {
                    city = c;
                    sea = l;
                    break;
                }
            }
            if (city != null) break;
        }
        assertNotNull(city, "map needs a coastal city");
    }

    private Unit place(Type t, Player p, Location loc) {
        Unit u = game.createUnit(t, p, loc);
        p.addUnit(u);
        u.turn().beginTurn();
        return u;
    }

    private Unit loadedTransport(Player p) {
        Unit transport = place(Type.TRANSPORT, p, sea);
        for (int i = 0; i < 6; i++) {
            transport.addCarried(place(Type.INFANTRY, p, sea));
        }
        return transport;
    }

    @Test
    public void unloadingNeverEntersAnEnemyCity() {
        city.setOwner(human);
        Unit transport = loadedTransport(robot);

        transport.unload();

        for (Unit u : game.unitsAtLocation(city.getLocation())) {
            assertNotSame(robot, u.getOwner(), "robot unit unloaded into human city: " + u);
        }
    }

    @Test
    public void unloadingNeverEntersAnUnownedCity() {
        Unit transport = loadedTransport(robot);
        assertNull(city.getOwner());

        transport.unload();

        assertTrue(game.unitsAtLocation(city.getLocation()).isEmpty(), "" + game.unitsAtLocation(city.getLocation()));
        assertNull(city.getOwner());
    }

    @Test
    public void unloadingIntoOwnCityStillWorks() {
        city.setOwner(robot);
        Unit transport = loadedTransport(robot);

        transport.unload();

        assertTrue(transport.carriedWeight() < 6, "cargo went ashore");
    }
}
