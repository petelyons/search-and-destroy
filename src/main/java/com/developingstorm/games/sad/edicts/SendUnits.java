package com.developingstorm.games.sad.edicts;

import com.developingstorm.games.sad.AirRange;
import com.developingstorm.games.sad.City;
import com.developingstorm.games.sad.Edict;
import com.developingstorm.games.sad.EdictType;
import com.developingstorm.games.sad.Game;
import com.developingstorm.games.sad.Player;
import com.developingstorm.games.sad.Travel;
import com.developingstorm.games.sad.Unit;
import com.developingstorm.games.sad.util.Log;
import com.developingstorm.games.sad.util.json.JsonObj;
import java.util.List;

public class SendUnits extends Edict {

    Travel travel;
    City dest;

    protected SendUnits(
        Player p,
        City c,
        EdictType t,
        Travel travel,
        City dest
    ) {
        super(p, c, t);
        this.travel = travel;
        this.dest = dest;
    }

    protected SendUnits(Player p, EdictType t, Travel travel, JsonObj json) {
        super(p, t, json);
        this.travel = travel;
        dest = p.getGame().getCity(json.getString("dest"));
    }

    public City destination() {
        return dest;
    }

    @Override
    public void execute(Game game) {
        List<Unit> units = unitsMatchingTravel(this.travel);
        boolean assignedOrders = false;
        if (!units.isEmpty()) {
            for (Unit u : units) {
                if (!AirRange.canReach(game, u, this.dest.getLocation())) {
                    continue; // a plane that would run dry on the way stays home
                }
                Log.debug(u, "Applying send edict. " + this.travel);
                u.orderMove(this.dest.getLocation());

                // If this unit was waiting for player orders, deselect it and queue for execution
                if (game.selectedUnit() == u) {
                    game.deselectUnit();
                    assignedOrders = true;
                }
                // Push to pendingPlay so it executes the edict order immediately
                u.getOwner().pushPendingPlay(u);
            }
        }
        // Wake up the game thread if we assigned orders to a unit that was waiting
        if (assignedOrders) {
            game.continueGame();
        }
    }

    public JsonObj toJson() {
        JsonObj obj = super.toJson();
        obj.put("dest", this.dest.toJsonLink());
        return obj;
    }
}
