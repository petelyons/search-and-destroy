package com.developingstorm.games.sad;

import static org.junit.jupiter.api.Assertions.*;

import com.developingstorm.games.hexboard.HexBoardMap;
import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.hexboard.LocationMap;
import com.developingstorm.games.sad.commands.GroupOrderCommand;
import com.developingstorm.games.sad.orders.Move;
import com.developingstorm.util.RandomUtil;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class GroupOrdersTest {

    private Game game;
    private Player human;
    private Robot robot;
    private Location sea;

    @BeforeEach
    public void setUp() {
        RandomUtil.setSeed(20261123L);
        LocationMap.init(50, 50);
        HexBoardMap map = HexBoardMap.loadMapAsResource(getClass(), "MedMap.sdm");
        human = new Player("Human", 1);
        robot = new Robot("Robot", 2);
        robot.setBrain(new com.developingstorm.games.sad.brain.RobotBrain(robot));
        game = new Game(new Player[] {human, robot}, map, new MockSaDBoardContext());
        sea = PatrolLookoutTest.openWater(game, 4, null);
    }

    private Unit place(Type t, Player owner, Location loc) {
        Unit u = game.createUnit(t, owner, loc);
        owner.addUnit(u);
        u.turn().beginTurn();
        return u;
    }

    private Location at(Location from, int d, int i) {
        int n = 0;
        for (Location l : from.getRing(d)) {
            if (from.distance(l) == d && n++ == i) {
                return l;
            }
        }
        throw new SaDException("no hex");
    }

    @Test
    public void selectsOnlyTheOwnersUncarriedUnitsInTheHexes() {
        Unit d1 = place(Type.DESTROYER, human, sea);
        Unit tr = place(Type.TRANSPORT, human, at(sea, 1, 0));
        Unit cargo = place(Type.INFANTRY, human, tr.getLocation());
        tr.addCarried(cargo);
        Unit enemy = place(Type.DESTROYER, robot, at(sea, 1, 2));
        Unit outside = place(Type.DESTROYER, human, at(sea, 3, 0));

        List<Unit> picked = GroupOrders.selectable(game, human,
            List.of(sea, tr.getLocation(), enemy.getLocation()));

        assertEquals(Set.of(d1, tr), new HashSet<>(picked));
        assertFalse(picked.contains(outside));
    }

    @Test
    public void countsAndFiltersByTravel() {
        Unit d = place(Type.DESTROYER, human, sea);
        Unit f = place(Type.FIGHTER, human, at(sea, 1, 0));
        Unit b = place(Type.BOMBER, human, at(sea, 1, 1));
        List<Unit> all = List.of(d, f, b);

        Map<Travel, Integer> counts = GroupOrders.countByTravel(all);
        assertEquals(Map.of(Travel.SEA, 1, Travel.AIR, 2), counts);
        assertEquals(List.of(f, b), GroupOrders.ofTravel(all, EnumSet.of(Travel.AIR)));
    }

    @Test
    public void landAppliesToAirborneAircraftAndWakeToSentries() {
        Unit d = place(Type.DESTROYER, human, sea);
        Unit f = place(Type.FIGHTER, human, at(sea, 1, 0));
        Location home = human.getCities().get(0).getLocation();
        Unit parked = place(Type.FIGHTER, human, home);
        d.orderSentry();

        assertEquals(List.of(f), GroupOrders.appliesTo(GroupOrder.LAND, List.of(d, f, parked)));
        assertEquals(List.of(d), GroupOrders.appliesTo(GroupOrder.WAKE, List.of(d, f, parked)));
        assertEquals(List.of(d, f, parked), GroupOrders.appliesTo(GroupOrder.SKIP, List.of(d, f, parked)));
    }

    @Test
    public void convergingShipsTakeTheTargetAndTheNearestFreeWaterAroundIt() {
        Location far = at(sea, 4, 0);
        Unit a = place(Type.DESTROYER, human, far);
        Unit b = place(Type.DESTROYER, human, at(far, 1, 0));
        Unit c = place(Type.DESTROYER, human, at(far, 1, 3));

        Map<Unit, Location> dest = GroupOrders.convergeTargets(game, List.of(a, b, c), sea);

        assertEquals(3, new HashSet<>(dest.values()).size(), "one ship per hex");
        assertTrue(dest.containsValue(sea));
        for (Location l : dest.values()) {
            assertTrue(sea.distance(l) <= 1);
            assertTrue(game.getBoard().isWater(l));
        }
    }

    @Test
    public void convergeAvoidsHexesHeldByOtherUnits() {
        place(Type.DESTROYER, robot, sea);
        Unit a = place(Type.DESTROYER, human, at(sea, 3, 0));

        Map<Unit, Location> dest = GroupOrders.convergeTargets(game, List.of(a), sea);

        assertEquals(1, sea.distance(dest.get(a)));
    }

    @Test
    public void aPlaneCanShareTheTargetWithAShip() {
        Unit d = place(Type.DESTROYER, human, at(sea, 3, 0));
        Unit f = place(Type.FIGHTER, human, at(sea, 3, 1));

        Map<Unit, Location> dest = GroupOrders.convergeTargets(game, List.of(d, f), sea);

        assertEquals(sea, dest.get(d));
        assertEquals(sea, dest.get(f));
    }

    @Test
    public void everyoneFitsInAnOwnCity() {
        Location home = human.getCities().get(0).getLocation();
        Unit i1 = place(Type.INFANTRY, human, at(home, 2, 0));
        Unit i2 = place(Type.INFANTRY, human, at(home, 2, 1));

        Map<Unit, Location> dest = GroupOrders.convergeTargets(game, List.of(i1, i2), home);

        assertEquals(home, dest.get(i1));
        assertEquals(home, dest.get(i2));
    }

    @Test
    public void commandSentriesSkipsAndLands() {
        Unit d = place(Type.DESTROYER, human, sea);
        Unit f = place(Type.FIGHTER, human, at(sea, 1, 0));

        new GroupOrderCommand(List.of(d, f), GroupOrder.SLEEP, null).execute(game);
        assertTrue(d.inSentryMode());
        assertTrue(f.inSentryMode());

        new GroupOrderCommand(List.of(d, f), GroupOrder.LAND, null).execute(game);
        assertTrue(d.inSentryMode(), "ships ignore Land");
        assertEquals(OrderType.HEAD_HOME, f.getOrder().getType());

        new GroupOrderCommand(List.of(d), GroupOrder.WAKE, null).execute(game);
        assertNull(d.getOrder());
        assertFalse(d.life().isSleeping());
    }

    @Test
    public void commandMovesEachUnitToItsOwnHex() {
        Location far = at(sea, 4, 0);
        Unit a = place(Type.DESTROYER, human, far);
        Unit b = place(Type.DESTROYER, human, at(far, 1, 0));

        new GroupOrderCommand(List.of(a, b), GroupOrder.MOVE, sea).execute(game);

        Location ta = ((Move) a.getOrder()).getDestination();
        Location tb = ((Move) b.getOrder()).getDestination();
        assertNotEquals(ta, tb);
        assertTrue(ta.equals(sea) || tb.equals(sea));
    }
}
