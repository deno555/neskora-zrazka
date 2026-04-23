package io.github.xgaald.units;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import io.github.xgaald.AbstractUnit;
import io.github.xgaald.util.UnitMeta;

/**
 * Strelec na dlhý dosah.
 * <p>
 * Dedič z {@link AbstractUnit}. Nenulový {@code deadzone} znamená, že nemôže útočiť na susedné dlaždice – musí udržiavať odstup.
 */
@UnitMeta(displayName = "Human Ranged", maxHp = 8, damage = 3, attackRange = 3, cost = 200)
public class HumanRange extends AbstractUnit {

    private static final int attackRange = 3;
    private static final int deadzone = 2;
    private static final int maxHp = 8;
    private static final int damage = 3;

    private static Texture texture;

    /**
     * Načíta textúru pre lukostrelca.
     */
    public static void loadAssets() {
        texture = new Texture("range.png");
    }

    /**
     * Uvoľní textúru lukostrelca.
     */
    public static void disposeAssets() {
        if (texture != null) { texture.dispose(); texture = null; }
    }

    /**
     * Vytvorí nového lukostrelca.
     *
     * @param color farba jednotky (podľa hráča)
     * @param tileSizeScale mierka veľkosti dlaždice
     */
    public HumanRange(Color color, float tileSizeScale) {
        super(color, texture, tileSizeScale, attackRange, deadzone, maxHp, damage, false);
    }

    /** Vráti názov typu jednotky. */
    @Override
    public String getUnitTypeName() { return "HumanRange"; }
}
