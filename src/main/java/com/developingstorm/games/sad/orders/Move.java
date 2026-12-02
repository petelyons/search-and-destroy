package com.developingstorm.games.sad.orders;

import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.sad.City;
import com.developingstorm.games.sad.Game;
import com.developingstorm.games.sad.MapState;
import com.developingstorm.games.sad.Order;
import com.developingstorm.games.sad.OrderResponse;
import com.developingstorm.games.sad.OrderType;
import com.developingstorm.games.sad.Path;
import com.developingstorm.games.sad.ResponseCode;
import com.developingstorm.games.sad.SaDException;
import com.developingstorm.games.sad.Travel;
import com.developingstorm.games.sad.Type;
import com.developingstorm.games.sad.Unit;
import com.developingstorm.games.sad.combat.EnemyDetector;
import com.developingstorm.games.sad.util.Log;

/**

 *
 */
public class Move extends Order {

    protected Path lastPath = null;
    protected Location loc;
    private final boolean avoidEnemies; // Flag to enable enemy avoidance behavior

    // Opt-ins used by patrols (lookouts): stop instead of fighting, and stop to report
    private java.util.function.BooleanSupplier interrupt;
    private boolean stopAtEnemies;
    private Location blockedAt;

    public Move(Game g, Unit u, Location loc) {
        this(g, u, loc, false); // Default: no avoidance for backward compatibility
    }

    public Move(Game g, Unit u, Location loc, boolean avoidEnemies) {
        super(g, u, OrderType.MOVE);
        this.loc = loc;
        this.avoidEnemies = avoidEnemies;
    }

    protected Move(Game g, Unit u, OrderType t, Location loc) {
        this(g, u, t, loc, false);
    }

    protected Move(
        Game g,
        Unit u,
        OrderType t,
        Location loc,
        boolean avoidEnemies
    ) {
        super(g, u, t);
        this.loc = loc;
        this.avoidEnemies = avoidEnemies;
    }

    public Location getDestination() {
        return loc;
    }

    /** Checked after each step taken with moves left; returning true stops the move with INTERRUPTED. */
    public void setInterrupt(java.util.function.BooleanSupplier check) {
        this.interrupt = check;
    }

    /**
     * When set, a step onto a hex holding another player's unit (seen or not) or into a city
     * that isn't the mover's returns BLOCKED instead of attacking or entering it.
     */
    public void setStopAtEnemies(boolean stop) {
        this.stopAtEnemies = stop;
    }

    /** The hex that stopped the move with BLOCKED, or null. */
    public Location getBlockedAt() {
        return blockedAt;
    }

    private boolean interrupted() {
        return this.interrupt != null && this.interrupt.getAsBoolean();
    }

    private boolean blockedByEnemy(Location step) {
        if (!this.stopAtEnemies) {
            return false;
        }
        for (Unit u : this.game.unitsAtLocation(step)) {
            if (u.getOwner() != this.unit.getOwner()) {
                return true;
            }
        }
        City city = this.game.getBoard().getCity(step);
        return city != null && city.getOwner() != this.unit.getOwner();
    }

    @Override
    public Location getTarget() {
        return loc;
    }

    public OrderResponse executeInternal() {
        ResponseCode resp = ResponseCode.CANCEL_ORDER;

        if (loc == null) {
            throw new SaDException("No Move Order");
        }

        // Check if unit is still on a transport
        if (this.unit.isCarried()) {
            Log.info(
                this.unit,
                "Unit is on transport " +
                    this.unit.onboard +
                    ", executing move will unload"
            );
        }

        Location dest = loc;

        if (this.unit.getLocation().equals(dest)) {
            return new OrderResponse(ResponseCode.ORDER_COMPLETE, this, null);
        }

        if (this.unit.getLocation().distance(this.loc) > 1) {
            if (lastPath == null) {
                lastPath = this.unit.getPath(this.loc);
                if ((lastPath == null || this.lastPath.isEmpty()) && this.unit.turn().pathBlockedOnlyByUnits(this.loc)) {
                    // Units are in the way; wait for them to move and look again next turn
                    Log.info(this.unit, "Move: way to " + this.loc + " blocked by units, waiting");
                    this.lastPath = null;
                    return new OrderResponse(ResponseCode.TURN_COMPLETE, this, null);
                }
                if (lastPath == null || this.lastPath.isEmpty()) {
                    // Log specific reason for path failure
                    if (MapState.isBlocked(this.loc)) {
                        Log.error(
                            this.unit,
                            "Move CANCELLED: destination " +
                                this.loc +
                                " is blocked"
                        );
                    } else if (MapState.isBlocked(this.unit.getLocation())) {
                        Log.error(
                            this.unit,
                            "Move CANCELLED: starting location " +
                                this.unit.getLocation() +
                                " is blocked"
                        );
                    } else {
                        Log.error(
                            this.unit,
                            "Move CANCELLED: no path available from " +
                                this.unit.getLocation() +
                                " to " +
                                this.loc
                        );
                    }
                    resp = ResponseCode.CANCEL_ORDER;
                    return new OrderResponse(resp, this, null);
                }
            }

            while (this.unit.life().movesLeft() > 0 && !this.unit.isDead()) {
                // Arrived with moves to spare: the order is done (the path has no next step)
                if (this.unit.getLocation().equals(this.loc)) {
                    autoSleepIfAppropriate();
                    return new OrderResponse(ResponseCode.ORDER_COMPLETE, this, null);
                }
                // ENEMY DETECTION: Check for threats before each step
                if (this.avoidEnemies) {
                    int detectionRange = this.unit.getType().getDist() * 2;
                    Unit enemyThreat = EnemyDetector.detectNearbyEnemy(
                        this.unit,
                        this.game,
                        detectionRange
                    );

                    if (enemyThreat != null) {
                        // Check if we should engage or avoid
                        boolean shouldEngage = EnemyDetector.shouldEngageEnemy(
                            this.unit,
                            enemyThreat,
                            this.game,
                            0.7
                        );

                        if (!shouldEngage) {
                            // Avoid: Clear path to force recalculation around threat
                            Log.info(
                                this.unit,
                                "Move: avoiding enemy " +
                                    enemyThreat +
                                    " at " +
                                    enemyThreat.getLocation() +
                                    " - ending turn to avoid infinite loop"
                            );
                            this.lastPath = null;

                            // Complete turn instead of yielding to avoid infinite loop
                            // The unit will try again next turn when the tactical situation may have changed
                            return new OrderResponse(
                                ResponseCode.TURN_COMPLETE,
                                this,
                                null
                            );
                        } else {
                            // Favorable matchup: continue toward destination
                            Log.info(
                                this.unit,
                                "Move: willing to engage enemy " +
                                    enemyThreat +
                                    " (favorable odds)"
                            );
                        }
                    }
                }

                dest = this.lastPath.next(this.unit.getLocation());
                if (dest == null) {
                    int finalMove = this.unit.getLocation().distance(this.loc);
                    if (finalMove == 1) {
                        dest = loc;
                    } else if (this.unit.turn().pathBlockedOnlyByUnits(this.loc)) {
                        // Units are in the way; wait for them to move and look again next turn
                        Log.info(this.unit, "Move: way to " + this.loc + " blocked by units, waiting");
                        this.lastPath = null;
                        return new OrderResponse(ResponseCode.TURN_COMPLETE, this, null);
                    } else {
                        Log.error(
                            this.unit,
                            "Move CANCELLED: cannot find next step in path from " +
                                this.unit.getLocation() +
                                " to " +
                                this.loc +
                                " (distance: " +
                                finalMove +
                                ")"
                        );
                        return new OrderResponse(
                            ResponseCode.CANCEL_ORDER,
                            this,
                            null
                        );
                    }
                }
                Log.info(
                    this,
                    " Attempting move from " +
                        this.unit.getLocation() +
                        " to " +
                        dest +
                        " along path " +
                        this.lastPath +
                        " to " +
                        this.loc
                );
                if (blockedByEnemy(dest)) {
                    this.blockedAt = dest;
                    return new OrderResponse(ResponseCode.BLOCKED, this, null);
                }
                resp = this.game.resolveMove(this.unit, dest, this.loc);

                // If transport is in unloading mode and just completed a move step,
                // try to discharge units at this location
                if (
                    resp == ResponseCode.STEP_COMPLETE &&
                    this.unit.isUnloadingMode()
                ) {
                    this.unit.unload();
                }

                if (resp == ResponseCode.STEP_COMPLETE) {
                    if (interrupted()) {
                        return new OrderResponse(ResponseCode.INTERRUPTED, this, null);
                    }
                    continue;
                } else if (resp == ResponseCode.TURN_COMPLETE) {
                    // The last step of the turn can bring something into sight too
                    if (interrupted()) {
                        return new OrderResponse(ResponseCode.INTERRUPTED, this, null);
                    }
                    return new OrderResponse(resp, this, null);
                } else if (resp == ResponseCode.DIED) {
                    return new OrderResponse(resp, this, null);
                } else if (resp == ResponseCode.YIELD_PASS) {
                    // Mark this location as obstructed so we try alternate path next time
                    this.unit.turn().addObstruction(dest);
                    this.lastPath = null; // Clear path to force recalculation
                    return new OrderResponse(resp, this, null);
                } else {
                    Log.warn(
                        this.unit,
                        "Move CANCELLED: unexpected response code " +
                            resp +
                            " while moving to " +
                            dest
                    );
                    resp = ResponseCode.CANCEL_ORDER;
                    return new OrderResponse(resp, this, null);
                }
            }

            if (dest == this.loc) {
                resp = ResponseCode.ORDER_AND_TURN_COMPLETE;
                // Auto-sleep if destination reached (for land units without further orders)
                autoSleepIfAppropriate();
            } else {
                resp = ResponseCode.TURN_COMPLETE;
            }
            return new OrderResponse(resp, this, null);
        } else {
            // Check if unit has moves left before attempting single-step move
            if (!this.unit.life().hasMoves()) {
                Log.debug(
                    this.unit,
                    "No moves left, completing turn without moving"
                );
                return new OrderResponse(
                    ResponseCode.ORDER_AND_TURN_COMPLETE,
                    this,
                    null
                );
            }

            Log.info(
                this.unit,
                "Attempting move from " +
                    this.unit.getLocation() +
                    " to " +
                    dest
            );
            if (blockedByEnemy(dest)) {
                this.blockedAt = dest;
                return new OrderResponse(ResponseCode.BLOCKED, this, null);
            }
            resp = this.game.resolveMove(this.unit, dest, this.loc);

            // If transport is in unloading mode and completed a move,
            // try to discharge units at this location
            if (
                (resp == ResponseCode.STEP_COMPLETE ||
                    resp == ResponseCode.TURN_COMPLETE) &&
                this.unit.isUnloadingMode()
            ) {
                this.unit.unload();
            }

            if (resp == ResponseCode.TURN_COMPLETE) {
                Log.info(this.unit, "Unit reports turn complete");
            } else if (resp == ResponseCode.DIED) {
                Log.info(this.unit, "Unit died during move");
            } else if (resp == ResponseCode.CANCEL_ORDER) {
                Log.warn(this.unit, "Move CANCELLED by resolveMove");
                // Report the refusal as-is (it used to become ORDER_COMPLETE below)
                return new OrderResponse(resp, this, null);
            } else if (resp != ResponseCode.STEP_COMPLETE) {
                Log.warn(
                    this.unit,
                    "Move returned unexpected response: " + resp
                );
            }
            if (this.unit.life().movesLeft() > 0) {
                resp = ResponseCode.ORDER_COMPLETE;
                // Auto-sleep if destination reached (for land units without further orders)
                autoSleepIfAppropriate();
            } else {
                resp = ResponseCode.ORDER_AND_TURN_COMPLETE;
                // Auto-sleep if destination reached (for land units without further orders)
                autoSleepIfAppropriate();
            }

            return new OrderResponse(resp, this, null);
        }
    }

    /**
     * Automatically put the unit to sleep if appropriate:
     * Land unit reached an owned city that is producing a loader
     * (TRANSPORT or CARGO) — i.e. the unit is waiting to be picked up.
     * Otherwise leave the unit awake so the player can re-task it.
     */
    private void autoSleepIfAppropriate() {
        if (this.unit.getTravel() != Travel.LAND) {
            return;
        }

        if (!this.unit.getLocation().equals(this.loc)) {
            return;
        }

        City city = this.game.getBoard().getCity(this.unit.getLocation());
        if (city == null || city.getOwner() != this.unit.getOwner()) {
            return;
        }

        Type producing = city.getProduction();
        if (producing != Type.TRANSPORT && producing != Type.CARGO) {
            return;
        }

        Log.info(
            this.unit,
            "Auto-sleeping: reached owned city producing " + producing
        );
        this.unit.orderSentry();
    }

    //  public boolean complete() {
    //    return this.unit.getLocation().equals(this.loc);
    //  }
}
