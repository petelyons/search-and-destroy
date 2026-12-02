package com.developingstorm.games.sad.commands;

import static org.junit.jupiter.api.Assertions.*;

import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.hexboard.LocationMap;
import com.developingstorm.games.sad.Game;
import com.developingstorm.games.sad.MockSaDBoardContext;
import com.developingstorm.games.sad.Player;
import com.developingstorm.games.sad.Robot;
import com.developingstorm.games.sad.Type;
import com.developingstorm.games.sad.Unit;
import com.developingstorm.games.sad.orders.Patrol;
import com.developingstorm.util.RandomUtil;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The unit menu's Clear: wake the unit and drop whatever it was doing. */
public class ClearOrdersCommandTest {

    private Game game;
    private Location home;
    private Unit fighter;

    @BeforeEach
    public void setUp() {
        RandomUtil.setSeed(20261106L);
        LocationMap.init(50, 50);
        HexBoardMap map = HexBoardMap.loadMapAsResource(getClass(), "MedMap.sdm");
        Player human = new Player("Human", 1);
        Robot robot = new Robot("Robot", 2);
        robot.setBrain(new com.developingstorm.games.sad.brain.RobotBrain(robot));
        game = new Game(new Player[] {human, robot}, map, new MockSaDBoardContext());
        home = human.getCities().get(0).getLocation();
        fighter = game.createUnit(Type.FIGHTER, human, home);
        human.addUnit(fighter);
        fighter.turn().beginTurn();
    }

    @Test
    public void wakesASentry() {
        fighter.orderSentry();
        assertTrue(fighter.inSentryMode());

        new ClearOrdersCommand(fighter).execute(game);

        assertNull(fighter.getOrder());
        assertFalse(fighter.inSentryMode());
        assertFalse(fighter.life().isSleeping());
        assertFalse(fighter.turn().isReady() || fighter.turn().isDone(), "awaiting orders");
    }

    @Test
    public void removesAMoveOrder() {
        fighter.orderMove(Location.get(home.x + 3, home.y));

        new ClearOrdersCommand(fighter).execute(game);

        assertNull(fighter.getOrder());
        assertFalse(fighter.turn().isReady() || fighter.turn().isDone(), "awaiting orders");
    }

    @Test
    public void dropsASuspendedPatrol() {
        Patrol patrol = fighter.newPatrolOrder(List.of(home, Location.get(home.x + 1, home.y), home), Patrol.PatrolMode.LOOP);
        fighter.suspendPatrol(patrol);

        new ClearOrdersCommand(fighter).execute(game);

        assertNull(fighter.getSuspendedPatrol());
        assertFalse(fighter.resumePatrol());
    }

    @Test
    public void sentryWokenByASightingStaysAwake() {
        fighter.orderSentry();
        fighter.wakeFromSentry();

        new ClearOrdersCommand(fighter).execute(game);

        assertFalse(fighter.isWokenFromSentry(), "Skip would otherwise put it back to sleep");
    }

    @Test
    public void deadUnitIsIgnored() {
        game.killUnit(fighter);
        assertDoesNotThrow(() -> new ClearOrdersCommand(fighter).execute(game));
    }
}
