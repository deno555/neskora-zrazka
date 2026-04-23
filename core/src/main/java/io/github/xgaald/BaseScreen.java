package io.github.xgaald;

import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.graphics.Color;

/**
 * Abstraktný základ pre všetky obrazovky hry.
 */
public abstract class BaseScreen implements Screen {

    /**
     * Hlavná trieda hry.
     */
    protected final Main game;

    /**
     * Viewport s prispôsobením FitViewport.
     */
    protected final FitViewport viewport;

    /**
     * Písmo pre text.
     */
    protected final BitmapFont font;

    /**
     * Vytvorí základnú obrazovku.
     *
     * @param game hlavná trieda hry
     * @param worldWidth šírka sveta
     * @param worldHeight výška sveta
     */
    protected BaseScreen(Main game, float worldWidth, float worldHeight) {
        this.game = game;
        this.viewport = new FitViewport(worldWidth, worldHeight);

        font = new BitmapFont();
        font.getRegion().getTexture().setFilter(
            Texture.TextureFilter.Linear,
            Texture.TextureFilter.Linear
        );
        font.getData().setScale(0.1f);
    }

    /**
     * Spracováva vstup hráča.
     */
    protected abstract void handleInput();

    /**
     * Vykresľuje obsah obrazovky.
     */
    protected abstract void drawContents();

    /**
     * Vráti farbu pozadia.
     */
    protected Color backgroundColor() { return Color.BLACK; }

    /**
     * Vykreslí jeden snímok.
     *
     * @param delta čas od posledného snímku
     */
    @Override
    public void render(float delta) {
        handleInput();
        ScreenUtils.clear(backgroundColor());
        viewport.apply();
        game.spriteBatch.setProjectionMatrix(viewport.getCamera().combined);
        game.spriteBatch.begin();
        drawContents();
        game.spriteBatch.end();
    }

    /**
     * Zmení veľkosť obrazovky.
     *
     * @param width nová šírka
     * @param height nová výška
     */
    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }

    /** Uvoľní zdroje. */
    @Override
    public void dispose() {
        font.dispose();
    }

    /** Zobrazí obrazovku. */
    @Override public void show() {}

    /** Pozastaví obrazovku. */
    @Override public void pause() {}

    /** Obnoví obrazovku. */
    @Override public void resume() {}

    /** Skryje obrazovku. */
    @Override public void hide() {}
}
