package com.developingstorm.games.sad.fx;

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
import com.developingstorm.util.RandomUtil;
import java.util.List;
import org.junit.jupiter.api.Test;

public class CityUnitsDialogTest {

    @Test
    public void sentryButtonWakesOnlyWhenEverySelectedUnitIsAlreadySentried() {
        RandomUtil.setSeed(20261106L);
        LocationMap.init(50, 50);
        HexBoardMap map = HexBoardMap.loadMapAsResource(getClass(), "MedMap.sdm");
        Player human = new Player("Human", 1);
        Robot robot = new Robot("Robot", 2);
        robot.setBrain(new com.developingstorm.games.sad.brain.RobotBrain(robot));
        Game game = new Game(new Player[] {human, robot}, map, new MockSaDBoardContext());
        Location home = human.getCities().get(0).getLocation();
        Unit asleep = game.createUnit(Type.INFANTRY, human, home);
        Unit awake = game.createUnit(Type.INFANTRY, human, home);
        asleep.orderSentry();

        assertFalse(CityUnitsDialog.sentryButtonWakes(List.of(asleep, awake)), "mixed: sentry them all");
        assertFalse(CityUnitsDialog.sentryButtonWakes(List.of(awake)));
        assertTrue(CityUnitsDialog.sentryButtonWakes(List.of(asleep)));
    }
}
