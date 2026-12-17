package com.developingstorm.games.sad.fx;

import static org.junit.jupiter.api.Assertions.*;

import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.hexboard.LocationMap;
import com.developingstorm.games.sad.City;
import com.developingstorm.games.sad.Continent;
import com.developingstorm.games.sad.Game;
import com.developingstorm.games.sad.MockSaDBoardContext;
import com.developingstorm.games.sad.Player;
import com.developingstorm.games.sad.Robot;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class ContinentControlTest {

    private Player a;
    private Player b;
    private Continent cont;

    @BeforeEach
    public void setUp() {
        com.developingstorm.util.RandomUtil.setSeed(20261217L);
        LocationMap.init(50, 50);
        HexBoardMap map = HexBoardMap.loadMapAsResource(Game.class, "MedMap.sdm");
        a = new Player("A", 1);
        Robot r = new Robot("B", 2);
        r.setBrain(new com.developingstorm.games.sad.brain.RobotBrain(r));
        b = r;
        Game game = new Game(new Player[] {a, b}, map, new MockSaDBoardContext());
        for (Continent c : game.getBoard().getContinents()) {
            if (c.getCities().size() >= 2
                    && c.getCities().stream().allMatch(city -> city.getOwner() == null)) {
                cont = c;
                break;
            }
        }
        assertNotNull(cont);
    }

    @Test
    public void noOwnedCitiesIsNone() {
        assertEquals(ContinentControl.State.NONE, ContinentControl.of(cont).getState());
    }

    @Test
    public void someCitiesIsPartial() {
        cont.getCities().get(0).setOwner(a);
        ContinentControl cc = ContinentControl.of(cont);
        assertEquals(ContinentControl.State.PARTIAL, cc.getState());
        assertEquals(List.of(a), cc.getOwners());
    }

    @Test
    public void everyCityIsFull() {
        for (City c : cont.getCities()) {
            c.setOwner(a);
        }
        assertEquals(ContinentControl.State.FULL, ContinentControl.of(cont).getState());
    }

    @Test
    public void twoOwnersIsContested() {
        cont.getCities().get(0).setOwner(b);
        cont.getCities().get(1).setOwner(a);
        ContinentControl cc = ContinentControl.of(cont);
        assertEquals(ContinentControl.State.CONTESTED, cc.getState());
        assertEquals(List.of(a, b), cc.getOwners());
    }
}
