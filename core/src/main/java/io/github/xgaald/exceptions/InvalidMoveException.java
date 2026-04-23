package io.github.xgaald.exceptions;

/**
 * Výnimka pri neplatnom pohybe jednotky.
 * Jednotka nemôže dosiahnuť cieľové políčko.
 */
public class InvalidMoveException extends GameException {

    private final int targetX;
    private final int targetY;

    /**
     * Vytvorí výnimku s cieľovou pozíciou a dôvodom.
     *
     * @param targetX cieľová stĺpec
     * @param targetY cieľový riadok
     * @param reason dôvod neplatnosti
     */
    public InvalidMoveException(int targetX, int targetY, String reason) {
        super(String.format("Cannot move to (%d,%d): %s", targetX, targetY, reason));
        this.targetX = targetX;
        this.targetY = targetY;
    }

    /**
     * Vráti cieľovú stĺpec.
     */
    public int getTargetX() {
        return targetX;
    }

    /**
     * Vráti cieľový riadok.
     */
    public int getTargetY() {
        return targetY;
    }
}
