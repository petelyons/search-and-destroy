package com.developingstorm.games.sad;

import static org.junit.jupiter.api.Assertions.*;
import com.developingstorm.games.hexboard.HexBoardContext;
import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.hexboard.LocationMap;
import com.developingstorm.games.sad.orders.Unload;
import org.junit.jupiter.api.Test;

public class TransportCityLoadTest {

    private Game game;
    private Player human;
    private City city;
    private Location sea;

    private void setUp() {
        com.developingstorm.util.RandomUtil.setSeed(20260930L);
        LocationMap.init(50, 50);
        HexBoardMap map = HexBoardMap.loadMapAsResource(getClass(), "MedMap.sdm");
        HexBoardContext ctx = new MockSaDBoardContext();
        human = new Player("Human", 1);
        Robot robot = new Robot("Robot", 2);
        robot.setBrain(new com.developingstorm.games.sad.brain.RobotBrain(robot));
        game = new Game(new Player[] {human, robot}, map, ctx);
        for (City c : game.getBoard().getCities()) {
            if (!c.isCoastal()) continue;
            for (Location adj : c.getLocation().getRing(1)) {
                if (game.getBoard().isWater(adj) && game.unitsAtLocation(adj).isEmpty()) {
                    city = c;
                    sea = adj;
                    break;
                }
            }
            if (city != null) break;
        }
        city.setOwner(human);
    }

    private Unit add(Type t, Location at) {
        Unit u = game.createUnit(t, human, at);
        human.addUnit(u);
        return u;
    }

    private void sailIn(Unit tr) {
        tr.assignOrder(tr.newMoveOrder(city.getLocation()));
        tr.turn().attemptTurn();
        assertEquals(city.getLocation(), tr.getLocation());
    }

    @Test
    public void sentriedInfantryLoadWhenTransportArrives() {
        setUp();
        Unit a = add(Type.INFANTRY, city.getLocation());
        Unit b = add(Type.INFANTRY, city.getLocation());
        a.orderSentry();
        b.orderSentry();
        Unit tr = add(Type.TRANSPORT, sea);
        sailIn(tr);
        assertTrue(a.isCarried());
        assertTrue(b.isCarried());
    }

    @Test
    public void sentriedInfantryLoadWhenUnloadingTransportArrives() {
        setUp();
        Unit a = add(Type.INFANTRY, city.getLocation());
        a.orderSentry();
        a.turn().attemptTurn();
        Unit tr = add(Type.TRANSPORT, sea);
        new Unload(game, tr).executeInternal();
        sailIn(tr);
        assertTrue(a.isCarried());
    }

    @Test
    public void sentriedInfantryLoadOntoTransportAlreadyInCity() {
        setUp();
        Unit tr = add(Type.TRANSPORT, city.getLocation());
        Unit a = add(Type.INFANTRY, city.getLocation());
        a.orderSentry();
        a.turn().attemptTurn();
        for (Unit u : human.getUnits()) u.turn().beginTurn();
        assertTrue(a.isCarried());
    }

    @Test
    public void skippedInfantryLoadWhenTransportArrives() {
        setUp();
        Unit a = add(Type.INFANTRY, city.getLocation());
        a.assignOrder(new com.developingstorm.games.sad.orders.SkipTurn(game, a));
        Unit tr = add(Type.TRANSPORT, sea);
        sailIn(tr);
        assertTrue(a.isCarried());
        assertTrue(a.inSentryMode());
    }
}
