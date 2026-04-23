package io.github.xgaald.util;

import java.lang.annotation.*;

/**
 * Anotácia popisujúca základné štatistiky typu jednotky.
 * Skúmaná za behu pomocou reflexie v {@link UnitFactory#describeUnit}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface UnitMeta {
    /**
     * Zobrazovaný názov jednotky.
     */
    String displayName();

    /**
     * Maximálne HP jednotky.
     */
    int maxHp();

    /**
     * Spôsobené poškodenie.
     */
    int damage();

    /**
     * Dosah útoku (v dlaždiciach).
     */
    int attackRange();

    /**
     * Cena výroby jednotky.
     */
    int cost() default 0;
}
