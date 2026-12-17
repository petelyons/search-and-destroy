package com.developingstorm.games.sad.brain;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.*;

import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.hexboard.LocationMap;
import com.developingstorm.games.sad.City;
import com.developingstorm.games.sad.Continent;
import com.developingstorm.games.sad.Game;
import com.developingstorm.games.sad.MockSaDBoardContext;
import com.developingstorm.games.sad.Order;
import com.developingstorm.games.sad.Player;
import com.developingstorm.games.sad.Robot;
import com.developingstorm.games.sad.Travel;
import com.developingstorm.games.sad.Type;
import com.developingstorm.games.sad.Unit;
import com.developingstorm.games.sad.orders.Move;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** A port building transports gets an inland city feeding it land units. */
public class TransportPortFeederTest {

    private Game game;
    private Robot a;
    private RobotBrain brain;
    private City port;
    private City inland;

    @BeforeEach
    public void setUp() {
        com.developingstorm.util.RandomUtil.setSeed(20261217L);
        LocationMap.init(50, 50);
        HexBoardMap map = HexBoardMap.loadMapAsResource(getClass(), "MedMap.sdm");
        a = new Robot("A", 1);
        brain = new RobotBrain(a);
        a.setBrain(brain);
        Robot b = new Robot("B", 2);
        b.setBrain(new RobotBrain(b));
        game = new Game(new Player[] {a, b}, map, new MockSaDBoardContext());

        // A continent with a port and an inland city, given wholly to A and explored
        Continent cont = null;
        for (Continent c : game.getBoard().getContinents()) {
            if (!c.coastalCities().isEmpty() && !c.inlandCities().isEmpty()) {
                cont = c;
                break;
            }
        }
        assumeTrue(cont != null);
        for (City c : cont.getCities()) {
            c.setOwner(a);
            c.produce(Type.INFANTRY);
        }
        for (Location l : cont.getLocations()) {
            a.markExploredDirect(l);
        }
        port = cont.coastalCities().get(0);
        inland = cont.inlandCities().get(0);
        port.produce(Type.TRANSPORT);
        inland.produce(Type.FIGHTER);
    }

    @Test
    public void portGetsAnInlandFeederBuildingLandUnits() {
        brain.startNewTurn();

        City feeder = null;
        for (City c : port.getContinent().inlandCities()) {
            if (brain.getBattleplan().feederPort(c) == port) {
                feeder = c;
            }
        }
        assertNotNull(feeder, "an inland city feeds the port");
        assertEquals(Travel.LAND, feeder.getProduction().getTravel());
        assertEquals(Travel.LAND, brain.getBattleplan().productionChoice(feeder).getTravel());
    }

    @Test
    public void unitsBuiltByTheFeederGoToThePort() {
        brain.startNewTurn();
        City feeder = null;
        for (City c : port.getContinent().inlandCities()) {
            if (brain.getBattleplan().feederPort(c) == port) {
                feeder = c;
            }
        }
        assumeTrue(feeder != null);

        Unit u = game.createUnit(Type.INFANTRY, a, feeder.getLocation());
        a.addUnit(u);
        Order o = brain.getOrders(u);

        assertTrue(o instanceof Move, "got " + o);
        assertEquals(port.getLocation(), ((Move) o).getDestination());
    }

    @Test
    public void noFeederWithoutTransportProduction() {
        port.produce(Type.DESTROYER);
        brain.startNewTurn();
        for (City c : port.getContinent().getCities()) {
            assertNull(brain.getBattleplan().feederPort(c));
        }
    }
}
