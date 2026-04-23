package io.github.xgaald;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;

/**
 * Jednotlivá budova na mape. Dá sa zajmúť hráčom.
 */
public class Building implements Capturable, Renderable {

    /**
     * Typy budov s ochranou a príjmom.
     */
    public enum Type {
        /**
         * Zničená budova. Slabá obrana.
         */
        ABANDONED(1, 4, 100),
        /**
         * Továreň. Minimálna obrana.
         */
        FACTORY (1, 3, 0),
        /**
         * Pevnosť. Silná obrana.
         */
        INTACT (1, 2, 200);

        /**
         * Čitateľ zlomku priepustnosti.
         */
        public final int reductionNumerator;

        /**
         * Menovateľ zlomku priepustnosti.
         */
        public final int reductionDenominator;

        /**
         * Zlato za ťah.
         */
        public final int incomePerTurn;

        /**
         * Vytvorí typ budovy.
         *
         * @param num priepustnosť čitateľ
         * @param den priepustnosť menovateľ
         * @param income zlato za ťah
         */
        Type(int num, int den, int income) {
            this.reductionNumerator = num;
            this.reductionDenominator = den;
            this.incomePerTurn = income;
        }

        /**
         * Aplikuje zníženie poškodenia.
         *
         * @param rawDamage surové poškodenie
         * @return efektívne poškodenie
         */
        public int applyReduction(int rawDamage) {
            int taken = (rawDamage * (reductionDenominator - reductionNumerator)) / reductionDenominator;
            return Math.max(1, taken);
        }
    }

    /**
     * Stĺpec dlaždice.
     */
    public final int tileX;

    /**
     * Riadok dlaždice.
     */
    public final int tileY;

    /**
     * Typ budovy.
     */
    public final Type type;

    /**
     * Index vlastníka. -1 ak nezajatá.
     */
    public int ownerIndex = -1;

    /** Farba vlastníka. */
    private Color ownerColor = null;

    /** Sprite budovy. */
    private final TextureRegion region;

    /** Veľkosť dlaždice vo svetových jednotkách. */
    private final float tileSizeScale;

    /** Priehľadnosť farebného prekrytia. */
    private static final float overlayAlpha = 0.38f;

    /**
     * Vytvorí budovu na dlaždici.
     *
     * @param tileX stĺpec
     * @param tileY riadok
     * @param type typ budovy
     * @param region sprite budovy
     * @param tileSizeScale veľkosť dlaždice
     */
    public Building(int tileX, int tileY, Type type, TextureRegion region, float tileSizeScale) {
        this.tileX = tileX;
        this.tileY = tileY;
        this.type = type;
        this.region = region;
        this.tileSizeScale = tileSizeScale;
    }

    /** Má budova vlastníka? */
    @Override
    public boolean hasOwner() {
        return ownerIndex >= 0 && ownerColor != null;
    }

    /**
     * Zajme budovu pre hráča.
     *
     * @param playerIndex index hráča
     * @param teamColor farba tímu
     */
    @Override
    public void capture(int playerIndex, Color teamColor) {
        ownerIndex = playerIndex;
        ownerColor = new Color(teamColor);
    }

    /** Vráti index vlastníka. */
    @Override
    public int getOwnerIndex() {
        return ownerIndex;
    }

    /** Vykreslí budovu. */
    @Override
    public void draw(SpriteBatch batch) {
        batch.setColor(Color.WHITE);
        batch.draw(region, tileX * tileSizeScale, tileY * tileSizeScale, tileSizeScale, tileSizeScale);
    }

    /**
     * Vráti farbu prekrytia tímu.
     */
    public Color getOverlayColor() {
        if (!hasOwner()) return null;
        return new Color(ownerColor.r, ownerColor.g, ownerColor.b, overlayAlpha);
    }

    /**
     * Vráti stĺpec dlaždice.
     */
    public int getTileX() {
        return tileX;
    }

    /**
     * Vráti riadok dlaždice.
     */
    public int getTileY() {
        return tileY;
    }

    /**
     * Vráti typ budovy.
     */
    public Type getType() {
        return type;
    }
}
