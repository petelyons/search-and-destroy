package com.developingstorm.games.sad.brain;

import static org.junit.jupiter.api.Assertions.*;

import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.hexboard.LocationMap;
import com.developingstorm.games.sad.City;
import com.developingstorm.games.sad.Game;
import com.developingstorm.games.sad.MockSaDBoardContext;
import com.developingstorm.games.sad.Player;
import com.developingstorm.games.sad.Robot;
import com.developingstorm.games.sad.Travel;
import com.developingstorm.games.sad.Type;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The robot builds only land units until its continent is explored and all its cities taken. */
public class HomeContinentFirstTest {

    private Robot a;
    private RobotBrain brain;
    private City home;
    private Robot b;
    private Game game;

    @BeforeEach
    public void setUp() {
        com.developingstorm.util.RandomUtil.setSeed(20261216L);
        LocationMap.init(50, 50);
        HexBoardMap map = HexBoardMap.loadMapAsResource(getClass(), "MedMap.sdm");
        a = new Robot("A", 1);
        brain = new RobotBrain(a);
        a.setBrain(brain);
        Robot b = new Robot("B", 2);
        b.setBrain(new RobotBrain(b));
        game = new Game(new Player[] {a, b}, map, new MockSaDBoardContext());
        this.b = b;
        home = a.getCities().get(0);
    }

    @Test
    public void onlyLandUnitsWhileTheContinentIsUnconquered() {
        brain.startNewTurn();
        assertFalse(brain.getBattleplan().isContinentConquered(home.getContinent()));
        for (int i = 0; i < 5; i++) {
            assertEquals(Travel.LAND, brain.getBattleplan().productionChoice(home).getTravel());
        }
    }

    @Test
    public void conqueredOnceExploredAndEveryCityIsOurs() {
        for (City c : home.getContinent().getCities()) {
            c.setOwner(a);
        }
        for (Location l : home.getContinent().getLocations()) {
            a.markExploredDirect(l);
        }
        brain.startNewTurn();
        assertTrue(brain.getBattleplan().isContinentConquered(home.getContinent()));
    }

    private void conquerHome() {
        for (City c : home.getContinent().getCities()) {
            c.setOwner(a);
        }
        for (Location l : home.getContinent().getLocations()) {
            a.markExploredDirect(l);
        }
    }

    @Test
    public void losingACityRevertsToLandProduction() {
        org.junit.jupiter.api.Assumptions.assumeTrue(home.getContinent().getCities().size() > 1);
        conquerHome();
        home.produce(Type.DESTROYER);
        brain.startNewTurn();
        assertEquals(Type.DESTROYER, home.getProduction());

        City lost = home.getContinent().getOtherCities(home).get(0);
        lost.setOwner(b);
        brain.startNewTurn();

        assertFalse(brain.getBattleplan().isContinentConquered(home.getContinent()));
        assertEquals(Travel.LAND, home.getProduction().getTravel());
    }

    @Test
    public void enemyLandingContestsTheContinent() {
        conquerHome();
        Location near = null;
        for (Location l : home.getLocation().getRing(1)) {
            if (home.getContinent().getLocations().contains(l) && game.unitsAtLocation(l).isEmpty()
                    && !game.isCity(l)) {
                near = l;
            }
        }
        org.junit.jupiter.api.Assumptions.assumeTrue(near != null);
        b.addUnit(game.createUnit(Type.INFANTRY, b, near));
        home.produce(Type.BOMBER);
        a.startNewTurn();

        assertFalse(brain.getBattleplan().isContinentConquered(home.getContinent()));
        assertEquals(Travel.LAND, home.getProduction().getTravel());
    }
}
