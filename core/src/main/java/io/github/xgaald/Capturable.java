package io.github.xgaald;

import com.badlogic.gdx.graphics.Color;

/**
 * Štruktúra mapy zajateľná hráčom.
 */
public interface Capturable {
    /**
     * Má vlastníka?
     */
    boolean hasOwner();

    /**
     * Zajme štruktúru pre hráča.
     */
    void capture(int playerIndex, Color teamColor);

    /**
     * Vráti index vlastníka.
     */
    int getOwnerIndex();
}
