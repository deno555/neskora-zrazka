package io.github.xgaald.ai;

/**
 * AI stratégia pre hru
 */
public interface AIStrategy {

    /**
     * Vykoná ťah
     *
     * @param botPlayerIndex index pre pohyb umelých hráčov
     * @return the string
     */
    String executeTurn(int botPlayerIndex);
}
