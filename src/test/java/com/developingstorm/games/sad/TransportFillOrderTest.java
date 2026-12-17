package com.developingstorm.games.sad;

import static org.junit.jupiter.api.Assertions.*;

import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.hexboard.LocationMap;
import com.developingstorm.util.RandomUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Transports loading in the same city fill one at a time. */
public class TransportFillOrderTest {

    private Game game;
    private Player human;
    private Location cityLoc;
    private Unit empty;
    private Unit partial;

    @BeforeEach
    public void setUp() {
        RandomUtil.setSeed(20261216L);
        LocationMap.init(50, 50);
        HexBoardMap map = HexBoardMap.loadMapAsResource(getClass(), "MedMap.sdm");
        human = new Player("Human", 1);
        Robot robot = new Robot("Robot", 2);
        robot.setBrain(new com.developingstorm.games.sad.brain.RobotBrain(robot));
        game = new Game(new Player[] {human, robot}, map, new MockSaDBoardContext());

        City city = null;
        for (City c : game.getBoard().getCities()) {
            if (game.unitsAtLocation(c.getLocation()).isEmpty()) {
                city = c;
                break;
            }
        }
        assertNotNull(city);
        city.setOwner(human);
        cityLoc = city.getLocation();

        empty = place(Type.TRANSPORT);
        partial = place(Type.TRANSPORT);
        partial.addCarried(place(Type.INFANTRY));
        empty.orderSentry();
        partial.orderSentry();
        empty.life().sleep();
        partial.life().sleep();
    }

    private Unit place(Type t) {
        Unit u = game.createUnit(t, human, cityLoc);
        human.addUnit(u);
        u.turn().beginTurn();
        return u;
    }

    @Test
    public void autoLoadTopsUpTheFullerTransport() {
        Unit a = place(Type.INFANTRY);
        Unit b = place(Type.ARMOR);

        empty.autoLoad();

        assertSame(partial, a.onboard);
        assertSame(partial, b.onboard);
        assertFalse(empty.hasCargo());
    }

    @Test
    public void overflowGoesToTheNextTransport() {
        for (int i = 0; i < 6; i++) {
            place(Type.INFANTRY);
        }

        empty.autoLoad();

        assertEquals(6, partial.carriedWeight());
        assertEquals(1, empty.carriedWeight());
    }
}
