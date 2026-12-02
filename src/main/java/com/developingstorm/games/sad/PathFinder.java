package com.developingstorm.games.sad;

import com.developingstorm.games.hexboard.Location;
import java.util.HashSet;
import java.util.Set;

public class PathFinder {

    private Game game;
    private Unit unit;
    private Location dest;
    private Set<Location> blacklist; // lazy init
    private boolean obstructed;
    private Board board;

    public PathFinder(Unit u, Location dest) {
        unit = u;
        this.dest = dest;
        obstructed = false;
        game = this.unit.getOwner().getGame();
        board = this.game.getBoard();
    }

    public Path getPath() {
        Travel travel = this.unit.getTravel();

        Location start = this.unit.getLocation();
        if (start.distance(this.dest) == 1) {
        }

        if (travel == Travel.SEA && knownInvalidSeaDest(this.dest)) {
            return null;
        } else if (travel == Travel.LAND && knownInvalidLandDest(this.dest)) {
            return null;
        }

        // Units block the path only within this turn's move (plus the hex beyond); farther ones
        // will likely have moved by the time the mover gets there. If units within reach leave
        // no way through, the move is cancelled and the player gets the remaining moves.
        return this.game.calcTravelPath(this.unit.getOwner(), start, this.dest, travel, nearRadius());
    }

    private int nearRadius() {
        return Math.max(this.unit.life().movesLeft(), 1) + 1;
    }

    private boolean knownInvalidSeaDest(Location to) {
        return (
            this.game.isExplored(to) &&
            !(this.board.isCity(to) || this.board.isWater(to))
        );
    }

    private boolean knownInvalidLandDest(Location to) {
        return (this.game.isExplored(to) && !this.board.isLand(to));
    }

    public Location getDest() {
        return dest;
    }

    public void addObstruction(Location ob) {
        obstructed = true;
        if (blacklist == null) {
            blacklist = new HashSet<Location>();
        }
        this.blacklist.add(ob);
    }

    public boolean isKnownObstruction(Location ob) {
        if (this.blacklist != null) {
            return this.blacklist.contains(ob);
        }
        return false;
    }

    /**
     * Clear the obstruction blacklist for a new turn.
     * Keeps the destination and cached path, but clears temporary obstructions
     * that may no longer be valid.
     */
    public void clearObstructions() {
        if (this.blacklist != null) {
            this.blacklist.clear();
        }
        this.obstructed = false;
    }
}
