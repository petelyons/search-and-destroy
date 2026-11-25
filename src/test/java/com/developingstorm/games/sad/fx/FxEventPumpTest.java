package com.developingstorm.games.sad.fx;

import static org.junit.jupiter.api.Assertions.*;

import com.developingstorm.games.sad.events.GameEvent;
import com.developingstorm.games.sad.events.MapUpdatedEvent;
import com.developingstorm.games.sad.events.MoveRefusedEvent;
import com.developingstorm.games.sad.events.NewTurnEvent;
import com.developingstorm.games.sad.events.UnitSelectedEvent;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

public class FxEventPumpTest {

    private final List<Runnable> scheduled = new ArrayList<>();
    private final List<GameEvent> handled = new ArrayList<>();
    private final FxEventPump pump = new FxEventPump(scheduled::add, handled::add);

    @Test
    public void aBurstOfEventsSchedulesOneDrain() {
        for (int i = 0; i < 10_000; i++) {
            pump.submit(new UnitSelectedEvent(null));
        }
        assertEquals(1, scheduled.size());
    }

    @Test
    public void stateEventsKeepOnlyTheLatest() {
        NewTurnEvent last = new NewTurnEvent(3);
        pump.submit(new NewTurnEvent(1));
        pump.submit(new MapUpdatedEvent());
        pump.submit(new NewTurnEvent(2));
        pump.submit(last);
        scheduled.get(0).run();
        assertEquals(2, handled.size());
        assertSame(last, handled.get(1));
    }

    @Test
    public void oneOffEventsAreAllDeliveredInOrder() {
        MoveRefusedEvent a = new MoveRefusedEvent(null, null);
        MoveRefusedEvent b = new MoveRefusedEvent(null, null);
        pump.submit(a);
        pump.submit(new UnitSelectedEvent(null));
        pump.submit(b);
        scheduled.get(0).run();
        assertEquals(List.of(a, b), handled.stream().filter(e -> e instanceof MoveRefusedEvent).toList());
    }

    @Test
    public void eventsAfterADrainScheduleAnother() {
        pump.submit(new MapUpdatedEvent());
        scheduled.get(0).run();
        pump.submit(new MapUpdatedEvent());
        assertEquals(2, scheduled.size());
    }
}
