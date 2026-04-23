package io.github.xgaald;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

import java.util.logging.Logger;

/**
 * Abstraktný základ pre všetky herné jednotky.
 *
 * <p>Implementuje {@link Renderable}, {@link Attackable} a {@link Movable}.
 * Zapúzdruje všetky polia ako {@code private}/{@code protected}.
 * Poskytuje abstraktnú metódu {@link #getUnitTypeName()} pre runtime polymorfizmus.
 * Preťažuje {@link #takeDamage(int)} a {@link #takeDamage(int, String)} pre polymorfizmus v čase kompilácie.
 */
public abstract class AbstractUnit implements Renderable, Attackable, Movable {

    private static final Logger unitLogger = Logger.getLogger(AbstractUnit.class.getName());

    /**
     * Sprite použitý na vykreslenie. Balíkovo viditeľný pre rendery.
     */
    Sprite sprite;

    /** Stĺpec dlaždice na mape. */
    private int tileX;

    /** Riadok dlaždice na mape. */
    private int tileY;

    /** Maximálna Manhattan vzdialenosť útoku. */
    private final int attackRange;

    /**
     * Minimálna vzdialenosť útoku (mŕtva zóna).
     * Dlaždice bližšie ako táto hodnota nie sú cieľom.
     */
    private final int deadzone;

    /** Základné poškodenie na útok. */
    private final int damage;

    /** Maximálne životy. */
    private final int maxHp;

    /** Aktuálne životy. */
    private int currentHp;

    /**
     * Ak {@code true} jednotka sa nikdy nehýbe; ťahový systém ju preskakuje.
     * Používané {@link io.github.xgaald.units.HeroStatue}.
     */
    private final boolean immovable;

    /**
     * Vytvorí jednotku s kompletnou špecifikáciou štatistík.
     *
     * @param color farba tímu aplikovaná na sprite
     * @param texture zdrojová textúra pre sprite
     * @param tileSizeScale mierka svetových jednotiek na dlaždicu
     * @param attackRange maximálna vzdialenosť útoku (Manhattan)
     * @param deadzone minimálna vzdialenosť útoku; bližšie dlaždice sú nedosiahnuteľné
     * @param maxHp maximálne a počiatočné životy
     * @param damage poškodenie na útok
     * @param immovable ak {@code true} jednotka sa nikdy nehýbe
     */
    protected AbstractUnit(Color color, Texture texture, float tileSizeScale, int attackRange, int deadzone, int maxHp, int damage, boolean immovable) {
        this.attackRange = attackRange;
        this.deadzone = deadzone;
        this.maxHp = maxHp;
        this.currentHp = maxHp;
        this.damage = damage;
        this.immovable = immovable;

        if (texture != null) {
            sprite = new Sprite(texture);
            sprite.setSize(tileSizeScale, tileSizeScale);
            sprite.setColor(color);
        }
    }

    /**
     * Vráti zobrazovaný názov typu jednotky.
     * Prepísané každou konkrétnou podtriedou (runtime polymorfizmus).
     *
     * @return neprázdny čitateľný názov typu, napr. {@code "HumanMelee"}
     */
    public abstract String getUnitTypeName();

    /**
     * Vykreslí sprite jednotky do {@code batch}.
     *
     * @param batch aktívny {@link SpriteBatch}; musí byť spustený volajúcim
     */
    @Override
    public void draw(SpriteBatch batch) {
        sprite.draw(batch);
    }

    /**
     * {@inheritDoc}
     *
     * @return aktuálny stĺpec dlaždice
     */
    @Override
    public int getTileX() { return tileX; }

    /**
     * {@inheritDoc}
     *
     * @return aktuálny riadok dlaždice
     */
    @Override
    public int getTileY() { return tileY; }

    /**
     * {@inheritDoc}
     *
     * @return {@code true} ak je jednotka trvalo nehybná
     */
    @Override
    public boolean isImmovable() { return immovable; }

    /**
     * Umiestni jednotku na danú dlaždicu, orezá na hranice mapy, a zodpovedajúco aktualizuje pixelovú pozíciu spritu.
     *
     * @param tx stĺpec dlaždice
     * @param ty cieľový riadok dlaždice
     * @param maxX maximálny platný stĺpec (vrátane)
     * @param maxY maximálny platný riadok (vrátane)
     * @param tileSizeScale svetových jednotiek na dlaždicu
     */
    @Override
    public void snapToTile(int tx, int ty, int maxX, int maxY, float tileSizeScale) {
        tileX = com.badlogic.gdx.math.MathUtils.clamp(tx, 0, maxX);
        tileY = com.badlogic.gdx.math.MathUtils.clamp(ty, 0, maxY);
        sprite.setPosition(tileX * tileSizeScale, tileY * tileSizeScale);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Vráti {@code true} ak Manhattan vzdialenosť k {@code (tx,ty)} je v rozsahu [{@link #deadzone}, {@link #attackRange}].
     *
     * @param tx cieľový stĺpec dlaždice
     * @param ty cieľový riadok dlaždice
     * @return {@code true} ak je dlaždica platným cieľom útoku
     */
    @Override
    public boolean canAttackTile(int tx, int ty) {
        int dist = Math.abs(tx - tileX) + Math.abs(ty - tileY);
        return dist >= Math.max(1, deadzone) && dist <= attackRange;
    }

    /**
     * Aplikuje poškodenie {@code amount} na jednotku.
     * Polymorfizmus v čase kompilácie: deleguje na {@link #takeDamage(int, String)}.
     *
     * @param amount surové poškodenie (kladné celé číslo)
     * @return {@code true} ak je jednotka mŕtva ({@code currentHp <= 0})
     */
    @Override
    public boolean takeDamage(int amount) {
        return takeDamage(amount, "unknown");
    }

    /**
     * Aplikuje poškodenie {@code amount} a zaznamená meno útočníka pre logovanie.
     * Preťaženie metódy {@link #takeDamage(int)} (polymorfizmus v čase kompilácie).
     *
     * @param amount surové poškodenie
     * @param source zobrazovaný názov typu útočiacej jednotky
     * @return {@code true} ak je jednotka mŕtva
     */
    @Override
    public boolean takeDamage(int amount, String source) {
        currentHp = Math.max(0, currentHp - amount);
        unitLogger.fine(getUnitTypeName() + " at (" + tileX + "," + tileY + ")" + " took " + amount + " dmg from " + source + " → " + currentHp + "/" + maxHp + " HP");
        return isDead();
    }

    /**
     * {@inheritDoc}
     *
     * @return {@code true} keď {@link #currentHp} je nula
     */
    @Override
    public boolean isDead() { return currentHp <= 0; }

    /**
     * {@inheritDoc}
     *
     * @return základné poškodenie na útok
     */
    @Override
    public int getDamage() { return damage; }

    /**
     * {@inheritDoc}
     *
     * @return zostávajúce životy
     */
    @Override
    public int getCurrentHp() { return currentHp; }

    /**
     * {@inheritDoc}
     *
     * @return maximálne životy
     */
    @Override
    public int getMaxHp() { return maxHp; }

    /**
     * Vráti maximálny Manhattan dosah útoku.
     *
     * @return dosah útoku v dlaždiciach
     */
    public int getAttackRange() { return attackRange; }

    /**
     * Vráti minimálnu vzdialenosť útoku (mŕtvu zónu).
     * Dlaždice v tomto okruhu nie je možné cieliť.
     *
     * @return polomer mŕtvej zóny v dlaždiciach
     */
    public int getDeadzone() { return deadzone; }

    /**
     * Poskytuje interný sprite, aby ho rendery mohli zafarbiť pri pohybe jednotky.
     *
     * @return {@link Sprite} jednotky
     */
    public Sprite getSprite() { return sprite; }

    //Spätná kompatibilita

    /**
     * Vráti stĺpec dlaždice.
     *
     * @return súradnica X dlaždice
     * @deprecated Použite {@link #getTileX()} namiesto toho.
     */
    @Deprecated
    public int tileX() { return tileX; }

    /**
     * Vráti riadok dlaždice.
     *
     * @return súradnica Y dlaždice
     * @deprecated Použite {@link #getTileY()} namiesto toho.
     */
    @Deprecated
    public int tileY() { return tileY; }
}
