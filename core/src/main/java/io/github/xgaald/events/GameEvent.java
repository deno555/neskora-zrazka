package io.github.xgaald.events;

/**
 * Všetky typy herných eventov pre event zbrenicu.
 */
public enum GameEvent {
    /**
     * Unit zmenil pozíciu.
     */
    UNIT_MOVED,
    /**
     * Unit zaútočil.
     */
    UNIT_ATTACKED,
    /**
     * Unit zomrel.
     */
    UNIT_KILLED,
    /**
     * Statue bola zničená.
     */
    STATUE_DESTROYED,
    /**
     * Hráč prišiel o všetky postavy.
     */
    PLAYER_ELIMINATED,
    /**
     * Budova obsadená hráčom.
     */
    BUILDING_CAPTURED,
    /**
     * Pridané zlato hráčovy.
     */
    INCOME_GRANTED,
    /**
     * Nový unit vytvorený.
     */
    UNIT_PRODUCED,
    /**
     * Začiatok ťahu hráča.
     */
    TURN_STARTED,
    /**
     * Koniec ťahu hráča.
     */
    TURN_ENDED,
    /**
     * Hra má víťaza.
     */
    GAME_WON
}
