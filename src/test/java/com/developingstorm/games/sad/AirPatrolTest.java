package com.developingstorm.games.sad;

import static org.junit.jupiter.api.Assertions.*;

import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.hexboard.LocationMap;
import com.developingstorm.games.sad.edicts.AirPatrol;
import com.developingstorm.games.sad.orders.Patrol;
import com.developingstorm.games.sad.persistence.GameStateSerializer;
import com.developingstorm.util.RandomUtil;
import java.io.File;
import java.nio.file.Files;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * A city's Air Patrol: up to two fighters or bombers fly loops over the water around it, each
 * loop short enough to finish on one tank.
 */
public class AirPatrolTest {

    private Game game;
    private Player human;
    private City home;

    @BeforeEach
    public void setUp() {
        RandomUtil.setSeed(20261106L);
        LocationMap.init(50, 50);
        HexBoardMap map = HexBoardMap.loadMapAsResource(getClass(), "MedMap.sdm");
        human = new Player("Human", 1);
        Robot robot = new Robot("Robot", 2);
        robot.setBrain(new com.developingstorm.games.sad.brain.RobotBrain(robot));
        game = new Game(new Player[] {human, robot}, map, new MockSaDBoardContext());
        home = human.getCities().get(0);
    }

    private Unit place(Type t, Location loc) {
        Unit u = game.createUnit(t, human, loc);
        human.addUnit(u);
        u.turn().beginTurn();
        return u;
    }

    private List<Unit> onPatrol() {
        return AirPatrol.patrollers(human, home);
    }

    private static int loopFuel(Game game, List<Location> route) {
        int cost = 0;
        for (int i = 1; i < route.size(); i++) {
            cost += AirRange.fuelCost(game, route.get(i - 1), route.get(i));
        }
        return cost;
    }

    @Test
    public void atMostTwoPlanesPerCity() {
        for (int i = 0; i < 3; i++) {
            place(Type.FIGHTER, home.getLocation());
        }
        place(Type.BOMBER, home.getLocation());

        home.getGovernor().setAirPatrol();

        assertEquals(2, onPatrol().size());
        long idle = game.unitsAtLocation(home.getLocation()).stream().filter(u -> u.getOrder() == null).count();
        assertEquals(2, idle);
    }

    @Test
    public void cargoPlanesAreNotSentOnPatrol() {
        place(Type.CARGO, home.getLocation());

        home.getGovernor().setAirPatrol();

        assertTrue(onPatrol().isEmpty());
    }

    @Test
    public void planesStoppedToReportStillCount() {
        Unit a = place(Type.FIGHTER, home.getLocation());
        place(Type.FIGHTER, home.getLocation());
        home.getGovernor().setAirPatrol();
        a.suspendPatrol((Patrol) a.getOrder());

        Unit third = place(Type.FIGHTER, home.getLocation());
        home.getGovernor().execute();

        assertNull(third.getOrder());
        assertEquals(2, onPatrol().size());
    }

    @Test
    public void routeIsALoopFromTheCityThatFitsOneTank() {
        for (Type t : List.of(Type.FIGHTER, Type.BOMBER)) {
            List<Location> route = AirPatrolRoute.plan(game, home, t, List.of());
            assertNotNull(route, "" + t);
            assertEquals(4, route.size());
            assertEquals(home.getLocation(), route.get(0));
            assertEquals(home.getLocation(), route.get(3));
            assertTrue(loopFuel(game, route) < t.getFuel(), t + " loop " + loopFuel(game, route));
            assertTrue(loopFuel(game, route) >= t.getFuel() / 2, t + " loop is too short: " + loopFuel(game, route));
            assertTrue(route.get(1).distance(route.get(2)) >= t.getFuel() / 4, t + " waypoints bunched: " + route);
        }
    }

    @Test
    public void waypointsAreOverWater() {
        List<Location> route = AirPatrolRoute.plan(game, home, Type.FIGHTER, List.of());
        assertTrue(game.getBoard().isWater(route.get(1)));
        assertTrue(game.getBoard().isWater(route.get(2)));
    }

    @Test
    public void secondPatrolCoversDifferentWater() {
        List<Location> first = AirPatrolRoute.plan(game, home, Type.FIGHTER, List.of());
        List<Location> second = AirPatrolRoute.plan(game, home, Type.FIGHTER, List.of(first));
        int closest = Integer.MAX_VALUE;
        for (Location a : first.subList(1, 3)) {
            for (Location b : second.subList(1, 3)) {
                closest = Math.min(closest, a.distance(b));
            }
        }
        assertTrue(closest >= 4, "waypoints only " + closest + " apart: " + first + " / " + second);
    }

    @Test
    public void fighterFliesItsLoopForManyTurnsWithoutRunningDry() {
        Unit f = place(Type.FIGHTER, home.getLocation());
        home.getGovernor().setAirPatrol();
        int homeTurns = 0;
        int farthest = 0;
        for (int turn = 0; turn < 40; turn++) {
            f.turn().beginTurn();
            f.turn().attemptTurn();
            assertFalse(f.isDead(), "crashed on turn " + turn);
            if (f.getSuspendedPatrol() != null) {
                f.resumePatrol();
            }
            farthest = Math.max(farthest, f.getLocation().distance(home.getLocation()));
            if (f.getLocation().equals(home.getLocation())) {
                homeTurns++;
            }
        }
        assertTrue(farthest >= 4, "never left home: " + farthest);
        assertTrue(homeTurns >= 4, "landed " + homeTurns + " times");
        assertEquals(OrderType.PATROL, f.getOrder().getType());
    }

    @Test
    public void uncheckingSendsPatrolsHome() {
        Unit out = place(Type.FIGHTER, home.getLocation());
        Unit in = place(Type.FIGHTER, home.getLocation());
        home.getGovernor().setAirPatrol();
        out.turn().attemptTurn();
        assertNotEquals(home.getLocation(), out.getLocation());

        home.getGovernor().clearAirPatrol();

        assertEquals(OrderType.HEAD_HOME, out.getOrder().getType());
        assertEquals(OrderType.SENTRY, in.getOrder().getType());
        assertTrue(onPatrol().isEmpty());
    }

    @Test
    public void patrolKeepsItsCityThroughSaveAndLoad() throws Exception {
        Unit f = place(Type.FIGHTER, home.getLocation());
        home.getGovernor().setAirPatrol();
        assertSame(home, ((Patrol) f.getOrder()).getHomeCity());
        File file = Files.createTempFile("airpatrol", ".sav").toFile();
        file.deleteOnExit();
        new GameStateSerializer().saveGameToFile(game, file);

        Game loaded = new GameStateSerializer().loadGame(file, new MockSaDBoardContext());

        Unit back = loaded.units().stream()
            .filter(u -> u.getType() == Type.FIGHTER && !u.getOwner().isRobot())
            .findFirst().orElseThrow();
        City city = ((Patrol) back.getOrder()).getHomeCity();
        assertNotNull(city);
        assertEquals(home.getLocation(), city.getLocation());
    }
}
