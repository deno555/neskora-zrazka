package io.github.xgaald;

/**
 * Entita zaberajúca dlaždicu mapy.
 */
public interface Movable {
    /**
     * Vráti stĺpec dlaždice.
     */
    int getTileX();

    /**
     * Vráti riadok dlaždice.
     */
    int getTileY();

    /**
     * Prispôsobí pozíciu dlaždici.
     */
    void snapToTile(int tx, int ty, int maxX, int maxY, float tileSizeScale);

    /**
     * Je entita nepohyblivá?
     */
    boolean isImmovable();
}
