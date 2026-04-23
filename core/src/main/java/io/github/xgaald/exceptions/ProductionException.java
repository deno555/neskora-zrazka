package io.github.xgaald.exceptions;

/**
 * Výnimka pri zlyhaní výroby jednotky.
 * Výroba v továrni zlyhala.
 */
public class ProductionException extends GameException {
    /**
     * Vytvorí výnimku s dôvodom zlyhania.
     *
     * @param message opis chyby
     */
    public ProductionException(String message) {
        super(message);
    }
}
