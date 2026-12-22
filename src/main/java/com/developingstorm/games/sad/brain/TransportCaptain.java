package com.developingstorm.games.sad.brain;

import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.sad.Order;
import com.developingstorm.games.sad.Unit;
import com.developingstorm.games.sad.types.Transport;
import com.developingstorm.games.sad.util.Log;

public class TransportCaptain extends UnitCaptain<Transport> {

    public TransportCaptain(General gen, Battleplan plan) {
        super(gen, plan);
    }

    public TransportCaptain(
        General gen,
        Battleplan plan,
        OperationsCoordinator coordinator
    ) {
        super(gen, plan, coordinator);
    }

    @Override
    public Order plan(Transport u) {
        // If we have cargo and are at an unloading point, unload immediately
        // This takes priority even for operations (unloading is the goal!)
        if (u.hasCargo() && atUnloadPoint(u) && cargoCanLand(u)) {
            return unload(u);
        }

        // Check if assigned to an amphibious operation
        if (coordinator != null && coordinator.isAssigned(u)) {
            Order operationOrder = coordinator.getOperationOrder(u);
            if (operationOrder != null) {
                return operationOrder;
            }
        }

        Order order = null;

        // If we have cargo, head to expansion unloading point (prioritize areas with unoccupied cities).
        // No waiting for an escort: early on there are no warships, and a loaded transport
        // sitting at sea helps no one.
        // Top up before sailing while troops are on their way to this port
        if (u.hasCargo() && atLoadingPoint(u) && u.carriedWeight() < u.carriableWeight()
                && troopsHeadingHere(u)) {
            return sentry(u);
        }

        if (u.hasCargo()) {

            // Prioritize expansion zones with unoccupied cities
            order = goToExpansionUnloadingPoint(u);
            if (order == null) {
                order = goToUnloadingPoint(u);
            }
            if (order == null) {
                order = explore(u);
            }
            return order;
        }

        // If we're at a loading point, wait to pick up cargo
        if (atLoadingPoint(u)) {
            return sentry(u);
        }

        // Head to a loading point
        order = goToLoadingPoint(u);
        if (order == null) {
            order = explore(u);
        }
        return order;
    }

    /** A land unit committed to stage at this port is close and not yet aboard. */
    private boolean troopsHeadingHere(Transport t) {
        Location port = t.getLocation();
        com.developingstorm.games.sad.brain.commit.CommitmentBook book = memory().getCommitments();
        for (Unit u : plan.getPlayer().getUnits()) {
            if (u.getTravel() != com.developingstorm.games.sad.Travel.LAND || u.isCarried() || u.isDead()) {
                continue;
            }
            com.developingstorm.games.sad.brain.commit.Commitment c = book.get(u);
            if (c != null && c.kind == com.developingstorm.games.sad.brain.commit.CommitmentKind.STAGE
                    && port.equals(c.target) && u.getLocation().distance(port) <= plan.tuneInt(Tuning.TRANSPORT_WAIT_RADIUS)
                    && t.canCarry(u)) {
                return true;
            }
        }
        return false;
    }

    /** Some of the cargo has a free hex to step onto from here. */
    private boolean cargoCanLand(Transport u) {
        for (Unit c : u.carries) {
            if (u.isUnloadingMode() ? c.canDisembark() : canLandNextTo(c, u.getLocation())) {
                return true;
            }
        }
        return false;
    }

    private boolean canLandNextTo(Unit cargo, Location at) {
        com.developingstorm.games.sad.Game game = plan.getGame();
        for (Location n : at.getRing(1)) {
            if (game.getBoard().onBoard(n) && game.getBoard().isTravelable(cargo, n)
                    && game.canPlaceUnit(cargo, n)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Route transport to expansion zones (areas near unoccupied cities).
     * This prioritizes delivering troops to continents with unoccupied cities.
     */
    private Order goToExpansionUnloadingPoint(Transport u) {
        Location closestExpansion = u.getClosestLocation(
            plan.getExpandUnloadingPoints()
        );
        if (closestExpansion != null) {
            Log.info(
                u,
                "Going to expansion unloading point (near unoccupied cities)"
            );
            return u.newMoveOrder(closestExpansion);
        }
        return null;
    }
}
