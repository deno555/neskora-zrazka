package io.github.xgaald;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;

/**
 * Obrazovka víťazstva.
 */
public class WinScreen extends BaseScreen {

    private final Player winner;
    private final int winnerIndex;
    private final String winnerName;

    /**
     * Vytvorí obrazovku víťazstva.
     *
     * @param game hlavná trieda
     * @param winner víťazný hráč
     * @param winnerIndex index víťaza
     */
    public WinScreen(Main game, Player winner, int winnerIndex) {
        super(game, 640, 480);
        this.winner = winner;
        this.winnerIndex = winnerIndex;

        if (winnerIndex >= 0 && winnerIndex < GameInput.logTeamNames.length) {
            this.winnerName = GameInput.logTeamNames[winnerIndex];
        } else {
            this.winnerName = "Player " + (winnerIndex + 1);
        }
    }

    /** Spracuje vstup hráča. */
    @Override
    protected void handleInput() {
        if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER) ||
            Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE) ||
            Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) {

            game.setScreen(new MenuScreen(game));
            dispose();
        }
    }

    /** Vykreslí obsah obrazovky. */
    @Override
    protected void drawContents() {
        font.getData().setScale(5.5f);
        font.setColor(Color.GOLD);
        GlyphLayout titleLayout = new GlyphLayout(font, "VICTORY!");
        font.draw(game.spriteBatch, "VICTORY!", 320 - titleLayout.width / 2, 400);

        font.getData().setScale(4.0f);
        font.setColor(winner.color);
        String winnerText = winnerName + " Wins!";
        GlyphLayout winnerLayout = new GlyphLayout(font, winnerText);
        font.draw(game.spriteBatch, winnerText, 320 - winnerLayout.width / 2, 300);

        font.getData().setScale(2.5f);
        font.setColor(Color.WHITE);
        String congrats = "Congratulations!\nYou eliminated all other players.";
        GlyphLayout congratsLayout = new GlyphLayout(font, congrats);
        font.draw(game.spriteBatch, congrats, 320 - congratsLayout.width / 2, 220);

        font.getData().setScale(2.0f);
        font.setColor(new Color(0.7f, 0.7f, 0.9f, 1f));
        font.draw(game.spriteBatch, "Press ENTER or ESC to return to menu", 320 - 210, 110);

        font.getData().setScale(1f);
    }

    /** Vráti farbu pozadia. */
    @Override
    protected Color backgroundColor() {
        return new Color(0.02f, 0.05f, 0.15f, 1f);
    }
}
