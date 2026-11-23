package com.developingstorm.games.sad.commands;

import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.sad.AirRange;
import com.developingstorm.games.sad.Game;
import com.developingstorm.games.sad.GroupOrder;
import com.developingstorm.games.sad.GroupOrders;
import com.developingstorm.games.sad.Order;
import com.developingstorm.games.sad.Unit;
import com.developingstorm.games.sad.orders.SkipTurn;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Give one order to a group of units picked on the map, then let the turn carry on. Each unit
 * goes through {@link AssignOrderCommand}, so Skip still resumes a lookout's patrol or sentry.
 */
public class GroupOrderCommand implements GameCommand {

    private final List<Unit> units;
    private final GroupOrder order;
    private final Location target;

    /** @param target the hex a MOVE converges on; ignored by the other orders */
    public GroupOrderCommand(List<Unit> units, GroupOrder order, Location target) {
        this.units = new ArrayList<>(units);
        this.order = order;
        this.target = target;
    }

    @Override
    public void execute(Game game) {
        List<Unit> live = new ArrayList<>();
        for (Unit u : GroupOrders.appliesTo(this.order, this.units)) {
            if (!u.isDead()) {
                live.add(u);
            }
        }
        Map<Unit, Location> dest = this.order == GroupOrder.MOVE && this.target != null
            ? GroupOrders.convergeTargets(game, live, this.target)
            : Map.of();

        for (Unit u : live) {
            switch (this.order) {
                case MOVE:
                    Location to = dest.get(u);
                    if (to == null || to.equals(u.getLocation())
                        || !AirRange.canReach(game, u, to)) {
                        continue;
                    }
                    assign(game, u, u.newMoveOrder(to));
                    break;
                case SLEEP:
                    assign(game, u, u.newSentryOrder());
                    break;
                case WAKE:
                    u.clearOrders();
                    u.life().wake();
                    u.turn().updateOrderState();
                    break;
                case SKIP:
                    assign(game, u, new SkipTurn(game, u));
                    break;
                case LAND:
                    assign(game, u, u.newHeadHomeOrder());
                    break;
            }
            u.getOwner().pushPendingPlay(u);
        }
        new ResumeGameCommand(null).execute(game);
    }

    private static void assign(Game game, Unit u, Order o) {
        new AssignOrderCommand(u, o).execute(game);
    }
}
