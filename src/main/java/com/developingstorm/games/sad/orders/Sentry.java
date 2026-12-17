package com.developingstorm.games.sad.orders;

import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.sad.Game;
import com.developingstorm.games.sad.Order;
import com.developingstorm.games.sad.OrderResponse;
import com.developingstorm.games.sad.OrderType;
import com.developingstorm.games.sad.PatrolLookout;
import com.developingstorm.games.sad.ResponseCode;
import com.developingstorm.games.sad.Unit;
import java.util.List;

/**

 *
 */
public class Sentry extends Order {

    public Sentry(Game g, Unit u) {
        super(g, u, OrderType.SENTRY);
    }

    public OrderResponse executeInternal() {
        // A human sentry is a lookout: wake and report an unreported enemy in sight
        if (!this.unit.getOwner().isRobot() && !this.unit.isCarried()) {
            Unit seen = PatrolLookout.unreportedEnemyInSight(this.game, this.unit);
            if (seen != null) {
                this.unit.wakeFromSentry();
                PatrolLookout.reportSighting(this.game, this.unit, seen);
                ResponseCode code = this.unit.life().hasMoves()
                    ? ResponseCode.ORDER_COMPLETE
                    : ResponseCode.ORDER_AND_TURN_COMPLETE;
                return new OrderResponse(code, this, null);
            }
        }
        if (this.unit.canCarry()) {
            return executeTransport();
        } else {
            return executeNonTransport();
        }
    }

    private OrderResponse executeTransport() {
        this.unit.life().sleep();
        if (
            this.unit.carriableWeight() > 0 &&
            this.unit.carriedWeight() < this.unit.carriableWeight()
        ) {
            Location loc = this.unit.getLocation();
            List<Unit> ul = this.game.unitsBorderingLocation(loc);
            for (Unit u : ul) {
                if (u.isCarried() == false) {
                    // Top up the fullest loading transport here first
                    Unit target = this.unit.fullestLoaderFor(u);
                    if (target != null && target.canCarry(u)) {
                        target.addCarried(u);
                    }
                }
            }
        }
        if (this.unit.carriedWeight() < this.unit.carriableWeight()) {
            return new OrderResponse(ResponseCode.TURN_COMPLETE, this, null);
        } else {
            // Transport is fully loaded - wake it up so it can move
            this.unit.life().wake();
            return new OrderResponse(ResponseCode.ORDER_COMPLETE, this, null);
        }
    }

    private OrderResponse executeNonTransport() {
        this.unit.life().sleep();
        return new OrderResponse(ResponseCode.TURN_COMPLETE, this, null);
    }

    //  public boolean complete() {
    //    return !(this.unit.carriableWeight() == 0 || this.unit.carriedWeight() < this.unit
    //        .carriableWeight());
    //  }
    //
    //  public boolean isYielding() {
    //    return (this.unit.carriableWeight() == 0 || this.unit.carriedWeight() < this.unit
    //        .carriableWeight());
    //
    //  }
}
