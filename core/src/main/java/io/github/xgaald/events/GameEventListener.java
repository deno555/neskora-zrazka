package io.github.xgaald.events;

/**
 * Listener pre game events.
 * Funkčný interface podporuje použitie lambdy.
 */
@FunctionalInterface
public interface GameEventListener<T> {
    /**
     * Zavolaný keď sa registrovaný event udeje.
     *
     * @param event
     */
    void onEvent(GameEvent event, T payload);
}
