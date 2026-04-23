package io.github.xgaald.exceptions;

/**
 * Base runtime exception pre logické errory hry.
 */
public class GameException extends Exception {
    /**
     * Vytvorí exception s error správou.
     *
     * @param message opis erroru
     */
    public GameException(String message) {
        super(message);
    }

    /**
     * Vytvorí exception so správou a príčinou.
     *
     * @param message opis erroru
     * @param cause príčina erroru
     */
    public GameException(String message, Throwable cause) {
        super(message, cause);
    }
}
