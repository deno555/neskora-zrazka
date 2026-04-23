package io.github.xgaald;

/**
 * Jednotka schopná útočiť a prijímať poškodenie.
 */
public interface Attackable {
    /**
     * Môže jednotka útočiť na dlaždicu?
     *
     * @param tx stĺpec dlaždice
     * @param ty riadok dlaždice
     * @return true ak môže útočiť
     */
    boolean canAttackTile(int tx, int ty);

    /**
     * Prijme poškodenie.
     *
     * @param amount množstvo poškodenia
     * @return true ak jednotka zomrela
     */
    boolean takeDamage(int amount);

    /**
     * Prijme poškodenie s pôvodcom.
     *
     * @param amount množstvo poškodenia
     * @param source pôvodca útoku
     * @return true ak jednotka zomrela
     */
    boolean takeDamage(int amount, String source);

    /** Je jednotka mŕtva? */
    boolean isDead();

    /** Vráti poškodenie jednotky. */
    int getDamage();

    /** Vráti aktuálne HP. */
    int getCurrentHp();

    /** Vráti maximálne HP. */
    int getMaxHp();
}
