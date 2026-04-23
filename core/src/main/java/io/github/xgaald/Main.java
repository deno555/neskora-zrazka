package io.github.xgaald;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/**
 * Hlavná trieda hry.
 */
public class Main extends Game {

    /**
     * Dávkový renderer spritov.
     */
    public SpriteBatch spriteBatch;

    /** Vytvorí hru. */
    @Override
    public void create() {
        spriteBatch = new SpriteBatch();
        setScreen(new MenuScreen(this));
    }

    /** Uvoľní zdroje. */
    @Override
    public void dispose() {
        spriteBatch.dispose();
    }
}
