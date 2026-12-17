package com.developingstorm.games.sad.orders;

import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.sad.Game;
import com.developingstorm.games.sad.Order;
import com.developingstorm.games.sad.OrderResponse;
import com.developingstorm.games.sad.OrderType;
import com.developingstorm.games.sad.ResponseCode;
import com.developingstorm.games.sad.SaDException;
import com.developingstorm.games.sad.Travel;
import com.developingstorm.games.sad.Unit;
import com.developingstorm.games.sad.util.Log;
import java.util.List;

/**
 * Naval bombardment: a battleship or cruiser attacks an enemy land unit from an adjacent
 * hex without return fire. A target farther away is approached first (stopping short of
 * enemies); the bombardment happens once the ship is adjacent with moves left.
 */
public class Attack extends Order {

    private Location targetLocation;

    public Attack(Game g, Unit u, Location targetLocation) {
        super(g, u, OrderType.ATTACK);
        this.targetLocation = targetLocation;
    }

    /** True if {@code ship} can bombard: a battleship or cruiser. */
    public static boolean canBombard(Unit ship) {
        return ship != null && (ship.isBattleship() || ship.isCruiser());
    }

    /** The enemy land unit {@code ship} would bombard at {@code loc}, or null. */
    public static Unit bombardTarget(Game game, Unit ship, Location loc) {
        List<Unit> units = game.unitsAtLocation(loc);
        if (units == null) {
            return null;
        }
        for (Unit u : units) {
            if (u.getOwner() != ship.getOwner() && u.getTravel() == Travel.LAND && !u.isCarried()) {
                return u;
            }
        }
        return null;
    }

    @Override
    public Location getTarget() {
        return targetLocation;
    }

    @Override
    protected OrderResponse executeInternal() {
        if (targetLocation == null) {
            throw new SaDException("No target location for attack");
        }
        if (!canBombard(this.unit)) {
            Log.warn(this.unit, "Only battleships and cruisers can bombard");
            return cancel();
        }
        Unit targetUnit = bombardTarget(this.game, this.unit, targetLocation);
        if (targetUnit == null) {
            Log.warn(this.unit, "No enemy land unit to bombard at " + targetLocation);
            return cancel();
        }

        if (this.unit.getLocation().distance(targetLocation) > 1) {
            OrderResponse approach = approach();
            if (approach != null) {
                return approach;
            }
        }
        if (!this.unit.life().hasMoves()) {
            return new OrderResponse(ResponseCode.TURN_COMPLETE, this, null);
        }

        Log.info(this.unit, "Bombarding " + targetUnit + " at " + targetLocation);
        boolean targetDestroyed = this.game.getCombatResolver().resolveBombardment(
            this.unit,
            targetUnit
        );
        if (targetDestroyed) {
            Log.info(this.unit, "Bombardment destroyed " + targetUnit);
            this.game.killUnit(targetUnit);
        } else {
            Log.info(this.unit, "Bombardment damaged " + targetUnit + " but did not destroy it");
        }

        // Bombardment uses the rest of the turn (the ship never takes damage)
        return new OrderResponse(ResponseCode.ORDER_AND_TURN_COMPLETE, this, null);
    }

    /**
     * Move toward the nearest free hex next to the target. Returns null once adjacent (go on
     * to bombard), otherwise the response that ends this pass, keeping the order.
     */
    private OrderResponse approach() {
        Location spot = approachSpot();
        if (spot == null) {
            Log.warn(this.unit, "No hex next to " + targetLocation + " to bombard from");
            return cancel();
        }
        Move move = new Move(this.game, this.unit, spot);
        move.setStopAtEnemies(true);
        OrderResponse r = move.execute();
        if (this.unit.isDead()) {
            return new OrderResponse(ResponseCode.DIED, this, null);
        }
        if (this.unit.getLocation().distance(targetLocation) == 1) {
            return null;
        }
        if (r.getCode() == ResponseCode.CANCEL_ORDER) {
            return cancel();
        }
        // Not there yet (out of moves, or stopped short): keep the order for next turn
        return new OrderResponse(ResponseCode.TURN_COMPLETE, this, null);
    }

    private Location approachSpot() {
        Location best = null;
        int bestDist = Integer.MAX_VALUE;
        for (Location l : targetLocation.getRing(1)) {
            if (!this.game.getBoard().onBoard(l) || !this.game.getBoard().isTravelable(this.unit, l)) {
                continue;
            }
            if (!l.equals(this.unit.getLocation()) && !this.game.canPlaceUnit(this.unit, l)) {
                continue;
            }
            int d = this.unit.getLocation().distance(l);
            if (d < bestDist) {
                best = l;
                bestDist = d;
            }
        }
        return best;
    }

    private OrderResponse cancel() {
        return new OrderResponse(ResponseCode.CANCEL_ORDER, this, null);
    }

    public Location getTargetLocation() {
        return targetLocation;
    }

    @Override
    public String toString() {
        return "Attack(" + targetLocation + ")";
    }
}
