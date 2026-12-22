package com.developingstorm.games.sad;

import static org.junit.jupiter.api.Assertions.*;

import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.hexboard.LocationMap;
import com.developingstorm.games.sad.commands.GroupOrderCommand;
import com.developingstorm.games.sad.orders.Move;
import com.developingstorm.util.RandomUtil;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class AirRangeTest {

    private Game game;
    private Player human;
    private Location sea;

    @BeforeEach
    public void setUp() {
        RandomUtil.setSeed(20261123L);
        LocationMap.init(50, 50);
        HexBoardMap map = HexBoardMap.loadMapAsResource(getClass(), "MedMap.sdm");
        human = new Player("Human", 1);
        Robot robot = new Robot("Robot", 2);
        robot.setBrain(new com.developingstorm.games.sad.brain.RobotBrain(robot));
        game = new Game(new Player[] {human, robot}, map, new MockSaDBoardContext());
        sea = PatrolLookoutTest.openWater(game, 4, null);
    }

    private Unit place(Type t, Location loc) {
        Unit u = game.createUnit(t, human, loc);
        human.addUnit(u);
        u.turn().beginTurn();
        return u;
    }

    /** A hex exactly d away from {@code from} that is not a city. */
    private Location away(Location from, int d) {
        for (Location l : from.getRing(d)) {
            if (from.distance(l) == d && !game.isCity(l)) {
                return l;
            }
        }
        throw new SaDException("no hex at " + d);
    }

    @Test
    public void shortHopIsOk() {
        Unit f = place(Type.FIGHTER, sea); // 20 fuel
        assertEquals(AirRange.Reach.OK, AirRange.reach(game, f, away(sea, 10)));
    }

    @Test
    public void moreThanHalfTheFuelIsFar() {
        Unit f = place(Type.FIGHTER, sea);
        assertEquals(AirRange.Reach.FAR, AirRange.reach(game, f, away(sea, 11)));
        assertEquals(AirRange.Reach.FAR, AirRange.reach(game, f, away(sea, 19)));
    }

    @Test
    public void runningTheTankDryIsOutOfRange() {
        Unit f = place(Type.FIGHTER, sea);
        assertEquals(AirRange.Reach.OUT_OF_RANGE, AirRange.reach(game, f, away(sea, 20)));
        assertEquals(AirRange.Reach.OUT_OF_RANGE, AirRange.reach(game, f, away(sea, 30)));
    }

    @Test
    public void reachIsMeasuredAgainstFuelLeft() {
        Unit f = place(Type.FIGHTER, sea);
        for (int i = 0; i < 12; i++) {
            f.life().move(); // 8 fuel left
        }
        assertEquals(8, f.life().getFuel());
        assertEquals(AirRange.Reach.OK, AirRange.reach(game, f, away(sea, 4)));
        assertEquals(AirRange.Reach.FAR, AirRange.reach(game, f, away(sea, 5)));
        assertEquals(AirRange.Reach.OUT_OF_RANGE, AirRange.reach(game, f, away(sea, 8)));
    }

    @Test
    public void landingInOwnCityIsNeverFarAndTheLastStepIsFree() {
        City home = game.getBoard().getCities().get(0);
        home.setOwner(human);
        Location c = home.getLocation();
        Unit f = place(Type.FIGHTER, away(c, 20));
        assertEquals(AirRange.Reach.OK, AirRange.reach(game, f, c));
        Unit g = place(Type.FIGHTER, away(c, 21));
        assertEquals(AirRange.Reach.OUT_OF_RANGE, AirRange.reach(game, g, c));
    }

    @Test
    public void surfaceUnitsAreAlwaysOk() {
        Unit d = place(Type.DESTROYER, sea);
        assertEquals(AirRange.Reach.OK, AirRange.reach(game, d, away(sea, 40)));
    }

    @Test
    public void airPathSkipsPlanesThatCannotReachTheDestination() {
        City from = null, near = null, far = null;
        for (City a : game.getBoard().getCities()) {
            City n = null, x = null;
            for (City b : game.getBoard().getCities()) {
                int d = a.getLocation().distance(b.getLocation());
                if (b != a && d >= 15 && d <= 20) n = b;
                if (d > 25 && d <= 32) x = b;
            }
            if (n != null && x != null) {
                from = a; near = n; far = x;
                break;
            }
        }
        assertNotNull(from, "map needs cities at fighter and bomber range");
        from.setOwner(human);
        near.setOwner(human);
        far.setOwner(human);
        Unit fighter = place(Type.FIGHTER, from.getLocation());
        Unit bomber = place(Type.BOMBER, from.getLocation());

        from.getGovernor().setAirPathDest(far);

        assertFalse(fighter.getOrder() instanceof Move, "fighter cannot fly that far");
        assertTrue(bomber.getOrder() instanceof Move, "bomber can");

        from.getGovernor().setAirPathDest(near);
        assertTrue(fighter.getOrder() instanceof Move);
    }

    @Test
    public void groupMoveLeavesBehindPlanesThatCannotReach() {
        Unit f = place(Type.FIGHTER, sea);
        Unit b = place(Type.BOMBER, away(sea, 1));
        Location target = away(sea, 25);

        new GroupOrderCommand(List.of(f, b), GroupOrder.MOVE, target).execute(game);

        assertFalse(f.getOrder() instanceof Move);
        assertTrue(b.getOrder() instanceof Move);
    }

    /** A fighter on its last fuel, with as many moves as fuel left. */
    private Unit lastFuel(Location at, int fuel) {
        Unit f = place(Type.FIGHTER, at);
        while (f.life().getFuel() > fuel) {
            if (f.life().movesLeft() == 0) {
                f.life().resetForTurn();
            }
            f.life().move();
        }
        return f;
    }

    @Test
    public void aPlaneThatCannotReachAHavenMayStillMakeItsLastMove() {
        Unit f = lastFuel(sea, 1); // open water: no city or carrier next to it
        Location next = away(sea, 1);
        assertEquals(AirRange.Reach.OUT_OF_RANGE, AirRange.reach(game, f, next));
        assertTrue(AirRange.canReach(game, f, next), "lost anyway: may still move or attack");
    }

    @Test
    public void aPlaneThatCanStillLandMayNotFlyOffToCrash() {
        Unit f = lastFuel(sea, 2);
        Unit carrier = place(Type.CARRIER, away(sea, 2));
        Location other = null;
        for (Location l : sea.getRing(2)) {
            if (l.distance(carrier.getLocation()) > 1) {
                other = l;
                break;
            }
        }
        assertEquals(AirRange.Reach.OK, AirRange.reach(game, f, carrier.getLocation()));
        assertFalse(AirRange.canReach(game, f, other));
    }

    @Test
    public void landingOnACarrierOnTheLastFuelRefuels() {
        Unit f = lastFuel(sea, 1);
        Location next = away(sea, 1);
        Unit carrier = place(Type.CARRIER, next);
        assertEquals(AirRange.Reach.OK, AirRange.reach(game, f, next));

        f.orderMove(next);
        f.turn().attemptTurn();

        assertFalse(f.isDead());
        assertSame(carrier, f.onboard);
        assertEquals(f.life().getMaxFuel(), f.life().getFuel());
    }
}
