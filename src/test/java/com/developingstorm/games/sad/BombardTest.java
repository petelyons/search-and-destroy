package com.developingstorm.games.sad;

import static org.junit.jupiter.api.Assertions.*;

import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.hexboard.LocationMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class BombardTest {

    private Game game;
    private Player human;
    private Robot robot;
    private Location sea;
    private Location shore;

    @BeforeEach
    public void setUp() {
        com.developingstorm.util.RandomUtil.setSeed(20261217L);
        LocationMap.init(50, 50);
        HexBoardMap map = HexBoardMap.loadMapAsResource(getClass(), "MedMap.sdm");
        human = new Player("Human", 1);
        robot = new Robot("Robot", 2);
        robot.setBrain(new com.developingstorm.games.sad.brain.RobotBrain(robot));
        game = new Game(new Player[] {human, robot}, map, new MockSaDBoardContext());
        outer:
        for (int x = 2; x < 48; x++) {
            for (int y = 2; y < 48; y++) {
                Location l = Location.get(x, y);
                if (!game.getBoard().isWater(l) || !game.unitsAtLocation(l).isEmpty()) continue;
                for (Location n : l.getRing(1)) {
                    if (game.getBoard().isLand(n) && !game.isCity(n) && game.unitsAtLocation(n).isEmpty()) {
                        sea = l;
                        shore = n;
                        break outer;
                    }
                }
            }
        }
        assertNotNull(sea);
    }

    private Unit place(Player p, Type t, Location l) {
        Unit u = game.createUnit(t, p, l);
        p.addUnit(u);
        u.turn().beginTurn();
        return u;
    }

    @Test
    public void adjacentBombardmentDamagesTheTarget() {
        Unit ship = place(human, Type.BATTLESHIP, sea);
        Unit target = place(robot, Type.ARMOR, shore);
        new com.developingstorm.games.sad.commands.AssignOrderCommand(ship, ship.newAttackOrder(shore)).execute(game);
        ship.turn().attemptTurn();
        assertTrue(target.isDead() || target.life().hits < Type.ARMOR.getHits(), "target untouched: " + target);
    }

    @Test
    public void distantTargetIsApproachedThenBombarded() {
        // Start two hexes out to sea from the shore target
        Location start = null;
        for (Location l : shore.getRing(2)) {
            if (shore.distance(l) == 2 && game.getBoard().isWater(l) && game.unitsAtLocation(l).isEmpty()) {
                for (Location n : l.getRing(1)) {
                    if (n.distance(shore) == 1 && game.getBoard().isWater(n) && game.unitsAtLocation(n).isEmpty()) {
                        start = l;
                    }
                }
            }
        }
        org.junit.jupiter.api.Assumptions.assumeTrue(start != null);
        Unit ship = place(human, Type.CRUISER, start);
        Unit target = place(robot, Type.ARMOR, shore);
        new com.developingstorm.games.sad.commands.AssignOrderCommand(ship, ship.newAttackOrder(shore)).execute(game);
        ship.turn().attemptTurn();

        assertEquals(1, ship.getLocation().distance(shore));
        assertTrue(ship.turn().isDone());
        assertTrue(target.isDead() || target.life().hits < Type.ARMOR.getHits(),
            "bombarded after closing in");
    }

    @Test
    public void bombardingAnEmptyHexIsRefused() {
        Unit ship = place(human, Type.BATTLESHIP, sea);
        new com.developingstorm.games.sad.commands.AssignOrderCommand(ship, ship.newAttackOrder(shore)).execute(game);
        ship.turn().attemptTurn();
        assertNull(ship.getOrder());
        assertFalse(ship.turn().isDone());
    }
}
