package io.github.xgaald.util;

import com.badlogic.gdx.graphics.Color;
import io.github.xgaald.AbstractUnit;
import io.github.xgaald.exceptions.ProductionException;

import java.lang.reflect.Constructor;
import java.util.logging.Logger;

/**
 * Vytvára inštancie {@link AbstractUnit} podľa názvu triedy pomocou reflexie.
 *
 * <p>Toto je továreň + reflexia: nové typy jednotiek možno pridať
 * bez úpravy tejto triedy – volajúci len odovzdá plne kvalifikovaný názov triedy.
 */
public final class UnitFactory {

    private static final Logger factoryLog = Logger.getLogger(UnitFactory.class.getName());

    private UnitFactory() {} // pomocná trieda – bez inštancií

    /**
     * Vytvorí jednotku danej triedy.
     *
     * @param className plne kvalifikovaný názov triedy, napr. {@code "io.github.xgaald.units.HumanMelee"}
     * @param color farba tímu odovzdaná konštruktoru
     * @param tileSizeScale mierka svetových jednotiek na dlaždicu
     * @return nová inštancia jednotky
     * @throws ProductionException ak triedu nemožno nájsť alebo vytvoriť
     */
    public static AbstractUnit create(String className, Color color, float tileSizeScale)
        throws ProductionException {
        try {
            Class<?> cls = Class.forName(className);
            Constructor<?> ctor = cls.getConstructor(Color.class, float.class);
            AbstractUnit unit = (AbstractUnit) ctor.newInstance(color, tileSizeScale);
            factoryLog.fine("UnitFactory created " + className);
            return unit;
        } catch (ReflectiveOperationException e) {
            String msg = "Cannot create unit '" + className + "': " + e.getMessage();
            factoryLog.warning(msg);
            throw new ProductionException(msg);
        }
    }

    /**
     * Prečíta anotáciu {@code UnitMeta} z {@code cls} (ak existuje) a
     * vráti popisný reťazec – demonštruje použitie reflexie na
     * skúmanie anotácií za behu.
     *
     * @param cls trieda jednotky
     * @return popis jednotky
     */
    public static String describeUnit(Class<?> cls) {
        UnitMeta meta = cls.getAnnotation(UnitMeta.class);
        if (meta == null) return cls.getSimpleName() + " (no metadata)";
        return String.format("%s [hp=%d dmg=%d range=%d cost=%d]",
            meta.displayName(), meta.maxHp(), meta.damage(),
            meta.attackRange(), meta.cost());
    }
}
