package com.developingstorm.games.sad.turn;

import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.sad.Game;
import com.developingstorm.games.sad.Order;
import com.developingstorm.games.sad.OrderResponse;
import com.developingstorm.games.sad.OrderType;
import com.developingstorm.games.sad.Path;
import com.developingstorm.games.sad.PathFinder;
import com.developingstorm.games.sad.ResponseCode;
import com.developingstorm.games.sad.SaDException;
import com.developingstorm.games.sad.Unit;
import com.developingstorm.games.sad.events.MoveRefusedEvent;
import com.developingstorm.games.sad.util.Log;

public class UnitTurnState {

    private Game game;

    private OrderState orderState;
    private final Unit unit;
    private int attemptCounter;
    private PathFinder pathFinder;
    private boolean skipped;
    private boolean secondChanceUsed;
    private boolean movedWhileUnloading;

    public UnitTurnState(Game g, Unit u) {
        game = g;
        unit = u;
        attemptCounter = 0;
        updateOrderState();
    }

    /** Tell the UI a human player's order couldn't reach its target hex. */
    private void reportRefusal(Unit u, Order order) {
        if (u.getOwner().isRobot() || order == null) {
            return;
        }
        Location target = order.getTarget();
        if (target != null) {
            this.game.getEventBus().publish(new MoveRefusedEvent(u, target));
        }
    }

    private boolean executeOrder(Unit u, Order alt) {
        boolean blocked = false;
        Order executedOrder = (alt != null) ? alt : u.getOrder();
        OrderResponse response = u.execOrder(alt);
        if (response == null) {
            throw new SaDException("NO RESPONSE FROM UNIT!");
        }
        ResponseCode code = response.getCode();
        Log.debug(u, "Response from order: " + code);
        if (code == ResponseCode.CANCEL_ORDER) {
            Log.info(u, "Cancelling order");
            reportRefusal(u, executedOrder);
            u.clearOrders();
        } else if (code == ResponseCode.STEP_COMPLETE) {
            u.clearOrders();
        } else if (code == ResponseCode.ORDER_AND_TURN_COMPLETE) {
            // Check if a new order was assigned during execution (e.g., auto-sleep)
            if (u.getOrder() == executedOrder) {
                u.turn().clearOrderAndCompleteTurn();
            } else {
                // New order was assigned, just complete the turn
                u.turn().completeTurn();
            }
        } else if (code == ResponseCode.ORDER_COMPLETE) {
            // Check if a new order was assigned during execution (e.g., auto-sleep)
            if (u.getOrder() != executedOrder) {
                // New order was assigned, don't clear it
                Log.debug(
                    u,
                    "New order assigned during execution, preserving it"
                );
            } else {
                u.clearOrders();
            }
        } else if (code == ResponseCode.YIELD_PASS) {
            Log.debug(u, "Yielding this turn pass");
        } else if (code == ResponseCode.TURN_COMPLETE) {
            u.turn().completeTurn();
        } else if (code == ResponseCode.DIED) {
            u.turn().completeTurn();
        } else if (code == ResponseCode.BLOCKED) {
            Log.warn("Unit blocked");
            blocked = true;
        } else {
            Log.debug(this, "****Unhandled response code:" + code);
        }
        u.getOwner().adjustVisibility(u);
        return blocked;
    }

    public boolean attemptTurn() {
        Unit u = unit;
        Order alternate = null;
        this.attemptCounter++;

        if (this.attemptCounter > 2 && u.getOwner().isRobot()) {
            Log.warn("**** RANDOM MOVE ****");
            alternate = u.newRandomMoveOrder();
        }

        if (this.attemptCounter > 5 && u.getOwner().isRobot()) {
            //u.getOrder();
            Log.warn(u, "***ATTEMPT COUNTER EXCEEEDED****");
            u.turn().completeTurn();
        }
        if (u.isDead()) {
            Log.info(u, "Unit is dead. Skipping turn.");
            u.turn().completeTurn();
            return false; // Unit is dead, cannot play
        }
        Log.debug(this, "playing unit: " + u + " with order " + u.getOrder());

        if (!u.turn().isDone()) {
            if (executeOrder(u, alternate) && u.getOwner().isRobot()) {
                Log.warn("**** RANDOM MOVE2 ****");
                executeOrder(u, u.newRandomMoveOrder());
            }
        }
        return true;
    }

    public void beginTurn() {
        attemptCounter = 0;
        skipped = false;
        secondChanceUsed = false;
        movedWhileUnloading = false;
        // Clear obstructions but keep cached path for same destination
        if (pathFinder != null) {
            pathFinder.clearObstructions();
        }
        this.unit.life().resetForTurn();

        this.unit.repairAndRefuel();

        Order order = this.unit.getOrder();
        if (order != null && order.getType() == OrderType.SKIPTURN) {
            this.unit.clearOrders();
        }

        this.unit.autoLoad();

        // Check if unit is on a transport in unloading mode
        if (this.unit.isCarried() && this.unit.onboard.isUnloadingMode()) {
            // Only wake if this specific unit has a valid hex to disembark to
            if (this.unit.canDisembark()) {
                this.unit.life().wake();
                Log.info(this.unit, "Waking up for unloading from transport");
            }
        }

        updateOrderState();
    }

    public void completeTurn() {
        // Only burn moves if the unit is not carried
        // Carried units are cargo and shouldn't lose moves while being transported
        if (!this.unit.isCarried()) {
            this.unit.life().burnMoves();
        }
        if (this.unit.life().hasDied()) {
            this.game.killUnit(this.unit);
        }
        orderState = OrderState.DONE;
    }

    public void clearOrderAndCompleteTurn() {
        this.unit.clearOrders();
        completeTurn();
    }

    public String toString() {
        if (orderState == null) {
            return "UNKNOWN";
        }
        return this.orderState.toString();
    }

    public Path getPath(Location dest) {
        if (this.pathFinder != null && this.pathFinder.getDest().equals(dest)) {
        } else {
            pathFinder = new PathFinder(this.unit, dest);
        }
        return this.pathFinder.getPath();
    }

    public void addObstruction(Location dest) {
        if (this.pathFinder != null) {
            this.pathFinder.addObstruction(dest);
        }
    }

    public void updateOrderState() {
        if (this.unit.hasOrders()) {
            orderState = OrderState.READY;
        } else {
            orderState = OrderState.AWAITING_ORDERS;
        }
    }

    /** An unloading transport moved along the coast this turn. */
    public void markMovedWhileUnloading() {
        movedWhileUnloading = true;
    }

    /** True once after {@link #markMovedWhileUnloading()}. */
    public boolean consumeMovedWhileUnloading() {
        boolean moved = movedWhileUnloading;
        movedWhileUnloading = false;
        return moved;
    }

    /** This turn ended by skipping. */
    public void markSkipped() {
        skipped = true;
    }

    /**
     * Reopen a skipped turn once, so the unit can play again. Returns false if the turn
     * wasn't skipped or already got its second chance.
     */
    public boolean offerSecondChance() {
        if (!skipped || secondChanceUsed || orderState != OrderState.DONE) {
            return false;
        }
        skipped = false;
        secondChanceUsed = true;
        this.unit.clearOrders();
        this.unit.life().wake();
        updateOrderState();
        return true;
    }

    public boolean isDone() {
        return orderState == OrderState.DONE;
    }

    public boolean isReady() {
        return orderState == OrderState.READY;
    }

    public void setReady() {
        orderState = OrderState.READY;
    }

    public boolean isKnownObstruction(Location dest) {
        if (this.pathFinder != null) {
            return this.pathFinder.isKnownObstruction(dest);
        }
        return false;
    }
}
