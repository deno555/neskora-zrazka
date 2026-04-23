package io.github.xgaald.units;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import io.github.xgaald.AbstractUnit;
import io.github.xgaald.util.UnitMeta;

/**
 * Nepohyblivá jednotka reprezentujúca víťaznú podmienku.
 * <p>
 * Prepisuje {@link #getUnitTypeName()} – runtime polymorfizmus.
 * {@code immovable = true} sa odovzdáva rodičovskému konštruktoru,
 * takže ťahový systém ju automaticky preskakuje.
 */
@UnitMeta(displayName = "Hero Statue", maxHp = 30, damage = 0, attackRange = 0, cost = 0)
public class HeroStatue extends AbstractUnit {

    private static final int attackRange = 0;
    private static final int deadzone = 0;
    private static final int maxHp = 30;
    private static final int damage = 0;

    private static Texture texture;

    /**
     * Načíta textúru pre sochu hrdinu.
     */
    public static void loadAssets() {
        texture = new Texture("herostatue.png");
    }

    /**
     * Uvoľní textúru sochy hrdinu.
     */
    public static void disposeAssets() {
        if (texture != null) { texture.dispose(); texture = null; }
    }

    /**
     * Vytvorí novú sochu hrdinu.
     *
     * @param color farba jednotky (podľa hráča)
     * @param tileSizeScale mierka veľkosti dlaždice
     */
    public HeroStatue(Color color, float tileSizeScale) {
        super(color, texture, tileSizeScale, attackRange, deadzone, maxHp, damage, true /* immovable */);
    }

    /** Vráti názov typu jednotky. */
    @Override
    public String getUnitTypeName() {
        return "HeroStatue";
    }
}
