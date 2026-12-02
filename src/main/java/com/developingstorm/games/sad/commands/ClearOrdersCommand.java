package com.developingstorm.games.sad.commands;

import com.developingstorm.games.sad.Game;
import com.developingstorm.games.sad.Unit;

/**
 * The unit menu's Clear: wake the unit and drop its orders, so it waits for new ones.
 */
public class ClearOrdersCommand implements GameCommand {

    private final Unit unit;

    public ClearOrdersCommand(Unit unit) {
        this.unit = unit;
    }

    @Override
    public void execute(Game game) {
        if (unit == null || unit.isDead()) {
            return;
        }
        unit.clearAndWake();
        unit.getOwner().pushPendingPlay(unit);
    }
}
