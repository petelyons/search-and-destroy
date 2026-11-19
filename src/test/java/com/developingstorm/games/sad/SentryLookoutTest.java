package com.developingstorm.games.sad;

import static org.junit.jupiter.api.Assertions.*;

import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.hexboard.LocationMap;
import com.developingstorm.games.sad.commands.AssignOrderCommand;
import com.developingstorm.games.sad.events.GameEvent;
import com.developingstorm.games.sad.events.GameEventListener;
import com.developingstorm.games.sad.events.GameEventType;
import com.developingstorm.games.sad.events.PatrolReportEvent;
import com.developingstorm.games.sad.orders.SkipTurn;
import com.developingstorm.util.RandomUtil;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** A sentried human unit wakes to report an unreported enemy in sight; Skip puts it back on sentry. */
public class SentryLookoutTest {

    private Game game;
    private Player human;
    private Robot robot;
    private Location sea;
    private final List<PatrolReportEvent> reports = new ArrayList<>();

    @BeforeEach
    public void setUp() {
        RandomUtil.setSeed(20261106L);
        LocationMap.init(50, 50);
        HexBoardMap map = HexBoardMap.loadMapAsResource(getClass(), "MedMap.sdm");
        human = new Player("Human", 1);
        robot = new Robot("Robot", 2);
        robot.setBrain(new com.developingstorm.games.sad.brain.RobotBrain(robot));
        game = new Game(new Player[] {human, robot}, map, new MockSaDBoardContext());
        sea = PatrolLookoutTest.openWater(game, 5, null);
        game.getEventBus().addListener(new GameEventListener() {
            @Override
            public void onGameEvent(GameEvent e) {
                reports.add((PatrolReportEvent) e);
            }

            @Override
            public GameEventType[] getInterestedEventTypes() {
                return new GameEventType[] { GameEventType.PATROL_REPORT };
            }
        });
    }

    private Location hexAt(int d) {
        for (Location l : sea.getRing(d)) {
            if (sea.distance(l) == d && game.getBoard().isWater(l)) {
                return l;
            }
        }
        throw new SaDException("no hex at distance " + d);
    }

    private Unit place(Type t, Player owner, Location loc) {
        Unit u = game.createUnit(t, owner, loc);
        owner.addUnit(u);
        u.turn().beginTurn();
        return u;
    }

    private Unit sentried(Player owner) {
        Unit d = place(Type.DESTROYER, owner, sea);
        d.assignOrder(d.newSentryOrder());
        return d;
    }

    @Test
    public void sentryWakesForAnEnemyInSight() {
        Unit d = sentried(human);
        Unit enemy = place(Type.SUBMARINE, robot, hexAt(2));

        d.turn().attemptTurn();

        assertFalse(d.inSentryMode());
        assertFalse(d.life().isSleeping());
        assertTrue(d.isWokenFromSentry());
        assertFalse(d.turn().isDone(), "it waits for orders this turn");
        assertEquals(1, reports.size());
        assertEquals(PatrolReportEvent.Kind.SIGHTING, reports.get(0).getKind());
        assertSame(d, reports.get(0).getPatroller());
        assertTrue(reports.get(0).isFromSentry());
        assertTrue(human.isReported(enemy));
    }

    @Test
    public void sentryStaysAsleepWithNothingInSight() {
        Unit d = sentried(human);
        place(Type.SUBMARINE, robot, hexAt(Type.DESTROYER.getVisionDistance() + 2));

        d.turn().attemptTurn();

        assertTrue(d.inSentryMode());
        assertTrue(d.turn().isDone());
        assertTrue(reports.isEmpty());
    }

    @Test
    public void alreadyReportedEnemyDoesNotWakeTheSentry() {
        Unit d = sentried(human);
        Unit enemy = place(Type.SUBMARINE, robot, hexAt(2));
        human.markReported(enemy);

        d.turn().attemptTurn();

        assertTrue(d.inSentryMode());
        assertTrue(reports.isEmpty());
    }

    @Test
    public void robotSentriesDoNotWake() {
        Unit d = sentried(robot);
        place(Type.SUBMARINE, human, hexAt(2));

        d.turn().attemptTurn();

        assertTrue(d.inSentryMode());
        assertTrue(reports.isEmpty());
    }

    @Test
    public void carriedSentriesDoNotWake() {
        Unit tr = place(Type.TRANSPORT, human, sea);
        Unit inf = place(Type.INFANTRY, human, sea);
        tr.addCarried(inf);
        place(Type.DESTROYER, robot, hexAt(1));

        inf.turn().attemptTurn();

        assertTrue(inf.inSentryMode());
        assertFalse(inf.isWokenFromSentry());
    }

    @Test
    public void skipPutsAWokenSentryBackOnSentry() {
        Unit d = sentried(human);
        place(Type.SUBMARINE, robot, hexAt(2));
        d.turn().attemptTurn();

        new AssignOrderCommand(d, new SkipTurn(game, d)).execute(game);
        d.turn().attemptTurn();

        assertTrue(d.inSentryMode());
        assertFalse(d.isWokenFromSentry());
        assertTrue(d.turn().isDone());
        assertEquals(1, reports.size(), "the same enemy is not reported again");
    }

    @Test
    public void anotherOrderForgetsTheSentry() {
        Unit d = sentried(human);
        place(Type.SUBMARINE, robot, hexAt(2));
        d.turn().attemptTurn();

        d.assignOrder(d.newMoveOrder(hexAt(1)));

        assertFalse(d.isWokenFromSentry());
    }

    @Test
    public void wokenSentryCountsAsWaitingAfterASighting() {
        Unit d = sentried(human);
        assertFalse(d.isWaitingAfterSighting());
        place(Type.SUBMARINE, robot, hexAt(2));
        d.turn().attemptTurn();
        assertTrue(d.isWaitingAfterSighting());
    }

    @Test
    public void wokenSentrySurvivesSaveAndLoad() throws Exception {
        Unit d = sentried(human);
        place(Type.SUBMARINE, robot, hexAt(2));
        d.turn().attemptTurn();
        java.io.File f = java.nio.file.Files.createTempFile("woken", ".sav").toFile();
        f.deleteOnExit();
        new com.developingstorm.games.sad.persistence.GameStateSerializer().saveGameToFile(game, f);

        Game loaded = new com.developingstorm.games.sad.persistence.GameStateSerializer()
            .loadGame(f, new MockSaDBoardContext());

        Unit back = loaded.units().stream()
            .filter(u -> u.getType() == Type.DESTROYER && !u.getOwner().isRobot())
            .findFirst().orElseThrow();
        assertTrue(back.isWokenFromSentry());
        assertFalse(back.inSentryMode());
    }
}
