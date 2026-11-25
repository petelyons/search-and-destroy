package com.developingstorm.games.sad;

import static org.junit.jupiter.api.Assertions.*;

import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.hexboard.LocationMap;
import org.junit.jupiter.api.Test;

public class HumanPlayerTest {

    private Game game(Player a, Player b) {
        com.developingstorm.util.RandomUtil.setSeed(1L);
        LocationMap.init(50, 50);
        HexBoardMap map = HexBoardMap.loadMapAsResource(getClass(), "MedMap.sdm");
        for (Player p : new Player[] {a, b}) {
            if (p instanceof Robot r) r.setBrain(new com.developingstorm.games.sad.brain.RobotBrain(r));
        }
        return new Game(new Player[] {a, b}, map, new MockSaDBoardContext());
    }

    @Test
    public void robotOnlyGameHasNoHumanSoTheMapShowsEverything() {
        assertNull(game(new Robot("R1", 1), new Robot("R2", 2)).getHumanPlayer());
    }

    @Test
    public void theHumanIsFoundWhicheverSeatTheyTake() {
        Player h = new Player("H", 2);
        assertSame(h, game(new Robot("R1", 1), h).getHumanPlayer());
        Player h1 = new Player("H", 1);
        assertSame(h1, game(h1, new Robot("R2", 2)).getHumanPlayer());
    }
}
