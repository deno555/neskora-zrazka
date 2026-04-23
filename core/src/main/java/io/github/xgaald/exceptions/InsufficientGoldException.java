package io.github.xgaald.exceptions;

/**
 * Hodené ak hráč nemá dostatočne veľa goldu.
 */
public class InsufficientGoldException extends GameException {

    private final int required;
    private final int available;

    /**
     * Hodí exception s požadovaným a dostupným goldom.
     *
     * @param required potrebný gold
     * @param available dostupný gold hráč má
     */
    public InsufficientGoldException(int required, int available) {
        super(String.format("Need %dg but only have %dg", required, available));
        this.required = required;
        this.available = available;
    }

    /**
     * Vráti potrebný gold.
     */
    public int getRequired() {
        return required;
    }

    /**
     * Vráti dostupný gold.
     */
    public int getAvailable() {
        return available;
    }
}
