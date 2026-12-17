package com.developingstorm.games.sad.orders;

import com.developingstorm.games.sad.Game;
import com.developingstorm.games.sad.Order;
import com.developingstorm.games.sad.OrderResponse;
import com.developingstorm.games.sad.OrderType;
import com.developingstorm.games.sad.ResponseCode;
import com.developingstorm.games.sad.Unit;

/**

 *
 */
public class SkipTurn extends Order {

    public SkipTurn(Game g, Unit u) {
        super(g, u, OrderType.SKIPTURN);
    }

    public OrderResponse executeInternal() {
        // Cargo that skips unloading gets another chance once its transport's turn ends
        if (this.unit.isCarried()) {
            this.unit.turn().markSkipped();
        }
        return new OrderResponse(ResponseCode.TURN_COMPLETE, this, null);
    }
}
