package com.developingstorm.games.sad.fx;

import com.developingstorm.games.sad.City;
import com.developingstorm.games.sad.Continent;
import com.developingstorm.games.sad.Player;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Who controls a continent, judged by its cities. */
public final class ContinentControl {

    public enum State {
        /** No city on it is owned (or it has none). */
        NONE,
        /** One player owns every city. */
        FULL,
        /** One player owns some cities, the rest are unowned. */
        PARTIAL,
        /** Two or more players own cities on it. */
        CONTESTED,
    }

    private final State state;
    private final List<Player> owners;

    private ContinentControl(State state, List<Player> owners) {
        this.state = state;
        this.owners = owners;
    }

    public State getState() {
        return state;
    }

    /** The players owning cities on the continent, by id. */
    public List<Player> getOwners() {
        return owners;
    }

    public static ContinentControl of(Continent cont) {
        List<Player> owners = new ArrayList<>();
        boolean anyUnowned = false;
        List<City> cities = cont == null ? List.of() : cont.getCities();
        for (City c : cities) {
            Player p = c.getOwner();
            if (p == null) {
                anyUnowned = true;
            } else if (!owners.contains(p)) {
                owners.add(p);
            }
        }
        owners.sort(Comparator.comparingInt(Player::getId));
        State s;
        if (owners.isEmpty()) {
            s = State.NONE;
        } else if (owners.size() > 1) {
            s = State.CONTESTED;
        } else {
            s = anyUnowned ? State.PARTIAL : State.FULL;
        }
        return new ContinentControl(s, owners);
    }
}
