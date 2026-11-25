package com.developingstorm.games.sad.fx;

import com.developingstorm.games.sad.events.GameEvent;
import com.developingstorm.games.sad.events.GameEventType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Carries game events from the game thread to the FX thread in batches. A robot-only game
 * publishes thousands of events a second; one {@code Platform.runLater} per event queued work
 * faster than the FX thread could do it until the heap ran out. Here at most one drain is
 * pending at a time, and events that only refresh what is on screen keep just their latest.
 */
final class FxEventPump {

    /** Events whose handler redraws current state: only the newest of each matters. */
    private static final Set<GameEventType> LATEST_ONLY = EnumSet.of(
        GameEventType.UNIT_SELECTED,
        GameEventType.UNIT_TRACKED,
        GameEventType.UNIT_MOVED,
        GameEventType.MAP_UPDATED,
        GameEventType.NEW_TURN,
        GameEventType.WAITING_FOR_ORDERS,
        GameEventType.FLEET_CHANGED,
        GameEventType.GAME_PAUSED,
        GameEventType.GAME_RESUMED,
        GameEventType.PLAYER_TYPE_CHANGED
    );

    private final ConcurrentLinkedQueue<GameEvent> queue = new ConcurrentLinkedQueue<>();
    private final AtomicBoolean scheduled = new AtomicBoolean();
    private final Consumer<Runnable> scheduler;
    private final Consumer<GameEvent> handler;

    /**
     * @param scheduler runs a task on the FX thread ({@code Platform::runLater})
     * @param handler   handles one event on the FX thread
     */
    FxEventPump(Consumer<Runnable> scheduler, Consumer<GameEvent> handler) {
        this.scheduler = scheduler;
        this.handler = handler;
    }

    /** Any thread. */
    void submit(GameEvent event) {
        this.queue.add(event);
        if (this.scheduled.compareAndSet(false, true)) {
            this.scheduler.accept(this::drain);
        }
    }

    private void drain() {
        // Clear first: an event added while draining schedules the next drain
        this.scheduled.set(false);
        List<GameEvent> batch = new ArrayList<>();
        for (GameEvent e; (e = this.queue.poll()) != null; ) {
            batch.add(e);
        }
        for (GameEvent e : coalesce(batch)) {
            this.handler.accept(e);
        }
    }

    /** The batch in order, keeping only the last of each {@link #LATEST_ONLY} type. */
    static List<GameEvent> coalesce(List<GameEvent> batch) {
        Map<GameEventType, Integer> last = new EnumMap<>(GameEventType.class);
        for (int i = 0; i < batch.size(); i++) {
            last.put(batch.get(i).getEventType(), i);
        }
        List<GameEvent> out = new ArrayList<>();
        for (int i = 0; i < batch.size(); i++) {
            GameEventType t = batch.get(i).getEventType();
            if (!LATEST_ONLY.contains(t) || last.get(t) == i) {
                out.add(batch.get(i));
            }
        }
        return out;
    }
}
