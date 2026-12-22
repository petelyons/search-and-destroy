package com.developingstorm.games.sad;

import static org.junit.jupiter.api.Assertions.*;

import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.hexboard.LocationMap;
import com.developingstorm.games.sad.events.GameEvent;
import com.developingstorm.games.sad.events.GameEventListener;
import com.developingstorm.games.sad.events.GameEventType;
import com.developingstorm.util.RandomUtil;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Moves are planned around hexes a unit can't enter (a plane can't fly through a city that isn't
 * its own), and units in the way only matter when the mover is about to reach them: an order to
 * a hex hemmed in by other units many turns away is kept; units in the way within this turn's
 * move clear the order, leaving the player the unit's remaining moves.
 */
public class MovePathingTest {

    private Game game;
    private Player human;
    private City home;
    private final List<GameEvent> refusals = new ArrayList<>();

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
        for (int x = 0; x < 50; x++) {
            for (int y = 0; y < 50; y++) {
                human.markExploredDirect(Location.get(x, y)); // blockers only count on explored hexes
            }
        }
        game.getEventBus().addListener(new GameEventListener() {
            @Override
            public void onGameEvent(GameEvent e) {
                refusals.add(e);
            }

            @Override
            public GameEventType[] getInterestedEventTypes() {
                return new GameEventType[] { GameEventType.MOVE_REFUSED };
            }
        });
    }

    private Unit place(Type t, Location loc) {
        Unit u = game.createUnit(t, human, loc);
        human.addUnit(u);
        u.turn().beginTurn();
        return u;
    }

    private boolean free(Location l) {
        return game.getBoard().onBoard(l) && !game.isCity(l) && game.unitsAtLocation(l).isEmpty();
    }

    @Test
    public void fighterFliesAroundACityThatIsNotItsOwn() {
        int checked = 0;
        for (City c : game.getBoard().getCities()) {
            if (c.getOwner() != null) {
                continue;
            }
            List<Location> around = c.getLocation().getCircle(1);
            for (Location from : around) {
                for (Location to : around) {
                    if (from.distance(to) != 2 || !free(from) || !free(to)) {
                        continue;
                    }
                    Unit f = place(Type.FIGHTER, from);
                    Path p = f.getPath(to);
                    assertNotNull(p);
                    assertFalse(p.isOnPath(c.getLocation()), "path from " + from + " to " + to + " crosses " + c);
                    game.killUnit(f);
                    checked++;
                }
            }
        }
        assertTrue(checked > 20, "checked " + checked);
    }

    @Test
    public void fighterOrderedPastAnUnownedCityGetsThere() {
        int flown = 0;
        for (City c : game.getBoard().getCities()) {
            if (c.getOwner() != null) {
                continue;
            }
            for (Location from : c.getLocation().getCircle(1)) {
                for (Location to : c.getLocation().getCircle(1)) {
                    if (from.distance(to) == 2 && free(from) && free(to)) {
                        Unit f = place(Type.FIGHTER, from);
                        f.orderMove(to);
                        f.turn().attemptTurn();
                        assertEquals(to, f.getLocation(), "from " + from + " past " + c);
                        assertTrue(refusals.isEmpty());
                        game.killUnit(f);
                        flown++;
                    }
                }
            }
        }
        assertTrue(flown > 20, "flew " + flown);
    }

    /** A land hex 6+ hexes from home, on home's continent, with every land neighbour free. */
    private Location hemmedInSpot() {
        Location h = home.getLocation();
        for (Location d : h.getRing(9)) {
            if (d.distance(h) < 6 || !game.getBoard().isLand(d) || !free(d)) {
                continue;
            }
            boolean ok = true;
            for (Location n : d.getCircle(1)) {
                ok &= !game.getBoard().isLand(n) || free(n);
            }
            Path p = game.calcTravelPath(human, h, d, Travel.LAND, false, true);
            if (ok && p != null && p.isOnPath(h)) { // a failed search returns a path of just d
                return d;
            }
        }
        throw new SaDException("no spot");
    }

    private void hemIn(Location d) {
        for (Location n : d.getCircle(1)) {
            if (game.getBoard().isLand(n)) {
                place(Type.INFANTRY, n).orderSentry();
            }
        }
    }

    @Test
    public void orderToAHexHemmedInFarAwayIsKept() {
        Location d = hemmedInSpot();
        hemIn(d);
        Unit armor = place(Type.ARMOR, home.getLocation());

        armor.orderMove(d);
        armor.turn().attemptTurn();

        assertTrue(refusals.isEmpty(), "refused");
        assertNotEquals(home.getLocation(), armor.getLocation(), "should set off");
        assertEquals(OrderType.MOVE, armor.getOrder().getType());
    }

    @Test
    public void blockedWithinThisTurnsMoveClearsTheOrderAndKeepsTheMoves() {
        Location d = hemmedInSpot();
        hemIn(d);
        Location start = null;
        for (Location l : d.getCircle(2)) {
            if (game.getBoard().isLand(l) && free(l)) {
                start = l;
                break;
            }
        }
        assertNotNull(start);
        Unit armor = place(Type.ARMOR, start);

        armor.orderMove(d);
        armor.turn().attemptTurn();

        assertEquals(start, armor.getLocation());
        assertNull(armor.getOrder(), "order cleared");
        assertEquals(Type.ARMOR.getDist(), armor.life().movesLeft(), "moves kept for the player");
        assertFalse(armor.turn().isDone(), "waits for orders");
    }

    private Location openSea() {
        for (Location l : home.getLocation().getCircle(6)) {
            if (free(l) && !game.getBoard().isLand(l)) {
                boolean clear = true;
                for (Location n : l.getCircle(3)) {
                    if (!free(n)) clear = false;
                }
                if (clear) return l;
            }
        }
        return null;
    }

    @Test
    public void fighterWithOneMoveLeftStepsOneHex() {
        Location from = openSea();
        assertNotNull(from);
        Unit f = place(Type.FIGHTER, from);
        while (f.life().movesLeft() > 1) f.life().move();
        Location to = from.getRing(1).get(0);

        f.orderMove(to);
        f.turn().attemptTurn();

        assertTrue(refusals.isEmpty(), "refused: " + refusals);
        assertEquals(to, f.getLocation());
    }

    @Test
    public void fighterWithOneMoveLeftSetsOffOnALongerMove() {
        Location from = openSea();
        assertNotNull(from);
        Unit f = place(Type.FIGHTER, from);
        while (f.life().movesLeft() > 1) f.life().move();
        Location to = from.getRing(3).get(0);

        f.orderMove(to);
        f.turn().attemptTurn();

        assertTrue(refusals.isEmpty(), "refused: " + refusals);
        assertEquals(1, from.distance(f.getLocation()));
        assertEquals(OrderType.MOVE, f.getOrder().getType());
    }
}
