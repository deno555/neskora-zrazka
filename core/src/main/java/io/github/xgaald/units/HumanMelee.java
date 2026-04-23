package io.github.xgaald.units;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import io.github.xgaald.AbstractUnit;
import io.github.xgaald.util.UnitMeta;

/**
 * Bojovník na blízko s krátkym dosahom.
 * <p>
 * Dedič z {@link AbstractUnit} – ukazuje jednoduchú dedičnosť a prepisovanie metód ({@link #getUnitTypeName()}).
 * Anotácia {@link UnitMeta} je čítaná {@link io.github.xgaald.util.UnitFactory} pomocou reflexie za behu.
 */
@UnitMeta(displayName = "Human Melee", maxHp = 15, damage = 5, attackRange = 1, cost = 100)
public class HumanMelee extends AbstractUnit {

    private static final int attackRange = 1;
    private static final int deadzone = 0;
    private static final int maxHp = 15;
    private static final int damage = 5;

    private static Texture texture;

    /**
     * Načíta textúru pre bojovníka.
     */
    public static void loadAssets() {
        texture = new Texture("melee.png");
    }

    /**
     * Uvoľní textúru bojovníka.
     */
    public static void disposeAssets() {
        if (texture != null) { texture.dispose(); texture = null; }
    }

    /**
     * Vytvorí nového bojovníka.
     *
     * @param color farba jednotky (podľa hráča)
     * @param tileSizeScale mierka veľkosti dlaždice
     */
    public HumanMelee(Color color, float tileSizeScale) {
        super(color, texture, tileSizeScale, attackRange, deadzone, maxHp, damage, false);
    }

    /** Runtime polymorfizmus: prepisuje abstraktnú metódu. */
    @Override
    public String getUnitTypeName() { return "HumanMelee"; }
}
