package com.developingstorm.games.sad;

import static org.junit.jupiter.api.Assertions.*;

import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.hexboard.LocationMap;
import com.developingstorm.games.sad.orders.Patrol;
import com.developingstorm.util.RandomUtil;
import java.util.List;
import java.util.function.Predicate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * A plane on patrol starts a leg only if it can fly it and still reach a friendly city from the
 * far end; otherwise it goes home to refuel first. How much is in the tank doesn't matter.
 */
public class PatrolFuelTest {

    private Game game;
    private Player human;
    private Location home;

    @BeforeEach
    public void setUp() {
        RandomUtil.setSeed(20261106L);
        LocationMap.init(50, 50);
        HexBoardMap map = HexBoardMap.loadMapAsResource(getClass(), "MedMap.sdm");
        human = new Player("Human", 1);
        Robot robot = new Robot("Robot", 2);
        robot.setBrain(new com.developingstorm.games.sad.brain.RobotBrain(robot));
        game = new Game(new Player[] {human, robot}, map, new MockSaDBoardContext());
        home = human.getCities().get(0).getLocation();
    }

    private Location find(Predicate<Location> ok) {
        for (Location l : home.getRing(12)) {
            if (!game.isCity(l) && game.unitsAtLocation(l).isEmpty() && ok.test(l)) {
                return l;
            }
        }
        throw new SaDException("no hex");
    }

    /** A fighter at {@code at} with {@code fuel} left, patrolling home → at → b → home and heading for b. */
    private Unit fighter(Location at, Location b, int fuel) {
        Unit f = game.createUnit(Type.FIGHTER, human, at);
        human.addUnit(f);
        while (f.life().getFuel() > fuel) {
            f.life().move();
        }
        Patrol p = f.newPatrolOrder(List.of(home, at, b, home), Patrol.PatrolMode.LOOP);
        p.restoreState(2, false);
        f.assignOrder(p);
        f.turn().beginTurn();
        return f;
    }

    @Test
    public void carriesOnBelowHalfATankWhenTheLegIsAffordable() {
        // b is 3 from home (2 fuel to land), 5 from a: 7 fuel needed, 8 left (under half of 20)
        Location b = find(l -> l.distance(home) == 3);
        Location a = find(l -> l.distance(b) == 5 && l.distance(home) >= 4);
        Unit f = fighter(a, b, 8);

        f.turn().attemptTurn();

        assertEquals(b, f.getLocation());
        assertFalse(f.isDead());
    }

    @Test
    public void goesHomeAboveHalfATankWhenTheLegWouldStrandIt() {
        // b is 8 from home (7 fuel to land), 6 from a: 13 fuel needed, 12 left (over half of 20)
        Location b = find(l -> l.distance(home) == 8);
        Location a = find(l -> l.distance(b) == 6 && l.distance(home) == 4);
        Unit f = fighter(a, b, 12);

        f.turn().attemptTurn();

        assertTrue(f.getLocation().distance(home) < 4, "flew toward b: " + f.getLocation());
        assertEquals(OrderType.PATROL, f.getOrder().getType(), "keeps the patrol to resume after refuelling");
    }
}
