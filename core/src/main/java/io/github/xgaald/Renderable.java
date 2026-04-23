package io.github.xgaald;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/**
 * Oddeľuje vykresľovanie od hernej logiky.
 */
public interface Renderable {
    /**
     * Vykreslí objekt.
     */
    void draw(SpriteBatch batch);
}
