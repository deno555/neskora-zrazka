package io.github.xgaald;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;

/**
 * Obrazovka hlavného menu.
 */
public class MenuScreen extends BaseScreen {

    /** Maximálny počet hráčov. */
    private static final int maxPlayers = 4;

    /** Zoznam máp. */
    private final String[] maps = {
        "mapa/mapa1.tmx",
        "mapa/mapa2.tmx",
        "mapa/mapa3.tmx",
        "mapa/mapa4.tmx"
    };

    /** Názvy máp. */
    private final String[] mapNames = {
        "Map 1",
        "Map 2",
        "Map 3",
        "Map 4"
    };

    /** Počet ľudských hráčov. */
    private int numHumans = 1;

    /** Počet botov. */
    private int numBots = 1;

    /** Index vybranej mapy. */
    private int mapIndex = 0;

    /** Vybraná možnosť menu. */
    private int selectedOption = 0;

    /**
     * Vytvorí menu obrazovku.
     *
     * @param game hlavná trieda
     */
    public MenuScreen(Main game) {
        super(game, 640, 480);

        font.getRegion().getTexture().setFilter(
            com.badlogic.gdx.graphics.Texture.TextureFilter.Linear,
            com.badlogic.gdx.graphics.Texture.TextureFilter.Linear
        );
    }

    /** Spracuje vstup hráča. */
    @Override
    protected void handleInput() {
        if (Gdx.input.isKeyJustPressed(Input.Keys.UP)) {
            selectedOption = (selectedOption - 1 + 3) % 3;
        } else if (Gdx.input.isKeyJustPressed(Input.Keys.DOWN)) {
            selectedOption = (selectedOption + 1) % 3;
        }

        else if (Gdx.input.isKeyJustPressed(Input.Keys.LEFT)) {
            if (selectedOption == 0) {
                if (numHumans > 1) numHumans--;
            } else if (selectedOption == 1) {
                if (numBots > 0 && numHumans + numBots > 2) numBots--;
                else if (numBots > 1) numBots--;
            } else {
                mapIndex = (mapIndex - 1 + maps.length) % maps.length;
            }
        } else if (Gdx.input.isKeyJustPressed(Input.Keys.RIGHT)) {
            if (selectedOption == 0) {
                if (numHumans + numBots < maxPlayers) {
                    numHumans++;
                } else if (numBots > 1) {
                    numBots--;
                    numHumans++;
                }
                if (numBots < 1) numBots = 1;
                if (numHumans + numBots > maxPlayers) numHumans = maxPlayers - numBots;
            } else if (selectedOption == 1) {
                if (numHumans + numBots < maxPlayers) numBots++;
            } else {
                mapIndex = (mapIndex + 1) % maps.length;
            }
        }

        numHumans = Math.max(1, numHumans);
        numBots = Math.max(0, numBots);
        if (numHumans + numBots < 2) numBots = 2 - numHumans;
        if (numHumans + numBots > maxPlayers) numBots = maxPlayers - numHumans;

        if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
            game.setScreen(new GameScreen(game, maps[mapIndex], numHumans, numBots));
            dispose();
        }
    }

    /** Vykreslí obsah menu. */
    @Override
    protected void drawContents() {
        font.getData().setScale(4.8f);
        font.setColor(Color.YELLOW);

        GlyphLayout titleLayout = new GlyphLayout(font, "Neskora Zrazka");
        float titleX = 320 - titleLayout.width / 2f;

        font.draw(game.spriteBatch, "Neskora Zrazka", titleX, 420);

        font.getData().setScale(2.8f);

        float y = 295f;
        float x = 130f;

        String prefix = (selectedOption == 0) ? "> " : "  ";
        font.setColor(selectedOption == 0 ? Color.YELLOW : Color.WHITE);
        font.draw(game.spriteBatch, prefix + "Human Players : " + numHumans, x, y);

        y -= 58f;

        prefix = (selectedOption == 1) ? "> " : "  ";
        font.setColor(selectedOption == 1 ? Color.YELLOW : Color.WHITE);
        font.draw(game.spriteBatch, prefix + "Bots          : " + numBots, x, y);

        y -= 58f;

        prefix = (selectedOption == 2) ? "> " : "  ";
        font.setColor(selectedOption == 2 ? Color.YELLOW : Color.WHITE);
        font.draw(game.spriteBatch, prefix + "Map           : " + mapNames[mapIndex], x, y);

        font.getData().setScale(2.0f);
        font.setColor(new Color(0.55f, 0.85f, 0.55f, 1f));
        font.draw(game.spriteBatch, "    Total players : " + (numHumans + numBots) + " / " + maxPlayers, x, y - 50f);

        font.getData().setScale(1.75f);
        font.setColor(new Color(0.78f, 0.78f, 0.78f, 1f));

        font.draw(game.spriteBatch,
            "UP/DOWN = select     LEFT/RIGHT = change",
            48, 98);
        font.draw(game.spriteBatch,
            "ENTER = start game",
            180, 64);
    }

    /** Vráti farbu pozadia. */
    @Override
    protected Color backgroundColor() {
        return new Color(0.01f, 0.01f, 0.06f, 1f);
    }
}
