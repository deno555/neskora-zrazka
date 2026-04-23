package io.github.xgaald.events;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Zbernica pre herné udalosti.
 * Smeruje payload pre registrovaných listenerov.
 *
 * @param <T> the type parameter
 */
public class EventBus<T> {

    private static final Logger busLog = Logger.getLogger(EventBus.class.getName());

    private final Map<GameEvent, List<GameEventListener<T>>> listeners =
        new EnumMap<>(GameEvent.class);

    /**
     * Registruje listenerov pre špecifické eventy.
     *
     * @param event typ eventu na registrovanie
     * @param listener volanie na vykonanie
     */
    public void subscribe(GameEvent event, GameEventListener<T> listener) {
        listeners.computeIfAbsent(event, k -> new ArrayList<>()).add(listener);
    }

    /**
     * Odstrani listenera z špecifického eventu.
     *
     * @param event typ eventu
     * @param listener už zaregistrovaný listener
     */
    public void unsubscribe(GameEvent event, GameEventListener<T> listener) {
        List<GameEventListener<T>> list = listeners.get(event);
        if (list != null) list.remove(listener);
    }

    /**
     * Doručí event všetkým registrovaným listenerom.
     * Zachytí a zaloguje listener exceptiony.
     *
     * @param event typ eventu
     * @param payload event data payload
     */
    public void publish(GameEvent event, T payload) {
        List<GameEventListener<T>> list = listeners.getOrDefault(event, List.of());
        for (GameEventListener<T> l : list) {
            try {
                l.onEvent(event, payload);
            } catch (Exception ex) {
                busLog.warning("Listener threw during " + event + ": " + ex.getMessage());
            }
        }
    }
}
