package io.github.xgaald;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.ScreenViewport;

/**
 * Vykresľuje HUD (hlavička, menu, tlačidlá).
 */
public class HudRenderer implements Disposable {


    /** Farba pozadia menu. */
    private static final Color menuBg = new Color(0.08f, 0.08f, 0.12f, 0.96f);

    /** Farba okraja menu. */
    private static final Color menuBorder = new Color(0.85f, 0.85f, 0.85f, 0.90f);

    /** Farba tlačidla útoku. */
    private static final Color attackBtnBg = new Color(0.60f, 0.06f, 0.06f, 1f);

    /** Farba tlačidla ukončenia ťahu. */
    private static final Color endBtnBg = new Color(0.08f, 0.35f, 0.10f, 1f);

    /** Farba textu menu. */
    private static final Color menuText = new Color(1f, 1f, 1f, 1f);

    /** Farba oddeľovača. */
    private static final Color divider = new Color(0.35f, 0.35f, 0.35f, 0.80f);

    /** Farba zakázaného pozadia. */
    private static final Color disabledBg = new Color(0.22f, 0.22f, 0.25f, 1f);

    /** Farba zakázaného textu. */
    private static final Color disabledText = new Color(0.45f, 0.45f, 0.45f, 1f);

    /** Farba tlačidla zrušenia. */
    private static final Color cancelBtnBg = new Color(0.30f, 0.10f, 0.10f, 1f);

    /** Farba tlačidla bojovníka. */
    private static final Color meleeBtnBg = new Color(0.15f, 0.35f, 0.55f, 1f);

    /** Farba tlačidla lukostrelca. */
    private static final Color rangedBtnBg = new Color(0.35f, 0.15f, 0.55f, 1f);

    /** Farba aktívneho tlačidla preskočenia. */
    private static final Color skipBtnActive = new Color(0.20f, 0.20f, 0.45f, 1f);

    /** Farba okraja tlačidla preskočenia. */
    private static final Color skipBtnBorder = new Color(0.55f, 0.55f, 0.85f, 0.90f);

    /** Šírka plávajúceho menu. */
    private static final float menuWidth = 130f;

    /** Výška tlačidla. */
    private static final float btnHeight = 30f;

    /** Odsadenie tlačidla X. */
    private static final float btnPaddingX = 10f;

    /** Odsadenie menu Y. */
    private static final float menuPaddingY = 6f;

    /** Medzera oddeľovača. */
    private static final float dividerGap = 3f;

    /** Výška menu. */
    private static final float menuHeight = menuPaddingY + btnHeight + dividerGap + btnHeight + menuPaddingY;

    /** Odsadenie menu. */
    private static final float menuOffset = 8f;

    /** Šírka menu továrne. */
    private static final float factMenuWidth = 150f;

    /** Výška menu továrne. */
    private static final float factMenuHeight = menuPaddingY + btnHeight + dividerGap + btnHeight + dividerGap + btnHeight + menuPaddingY;

    /** Šírka tlačidla preskočenia. */
    private static final float skipBtnWidth = 130f;

    /** Okraj tlačidla preskočenia. */
    private static final float skipBtnMargin = 6f;

    /** Názvy tímov. */
    private static final String[] teamNames = {"Blue", "Red", "Green", "Yellow"};

    private final Main game;
    private final FitViewport viewport;
    private final ScreenViewport hudViewport;
    private final ShapeRenderer shapeRenderer;
    private final float tileSizeScale;

    private final BitmapFont turnFont;
    private final BitmapFont menuFont;
    private final GlyphLayout layout;

    private final Rectangle attackBtnRect = new Rectangle();
    private final Rectangle endBtnRect = new Rectangle();
    private final Rectangle skipMoveBtnRect = new Rectangle();
    private final Rectangle meleeBtnRect = new Rectangle();
    private final Rectangle rangedBtnRect = new Rectangle();
    private final Rectangle cancelBtnRect = new Rectangle();

    private String lastAction = "";

    /**
     * Vytvorí renderer HUD.
     *
     * @param game hlavná trieda
     * @param viewport viewport hry
     * @param shapeRenderer renderer tvarov
     * @param tileSizeScale veľkosť dlaždice
     */
    public HudRenderer(Main game, FitViewport viewport, ShapeRenderer shapeRenderer, float tileSizeScale) {
        this.game = game;
        this.viewport = viewport;
        this.shapeRenderer = shapeRenderer;
        this.tileSizeScale = tileSizeScale;

        hudViewport = new ScreenViewport();

        turnFont = new BitmapFont();
        turnFont.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        turnFont.getData().setScale(2f);

        menuFont = new BitmapFont();
        menuFont.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        menuFont.getData().setScale(1.4f);

        layout = new GlyphLayout();
    }

    /**
     * Vykreslí tlačidlo preskočenia ťahu.
     */
    public void drawSkipMoveButton(boolean hasSelection) {
        hudViewport.update(Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), true);

        float totalWorldH = GameScreen.mapHeight + GameScreen.headerHeight;
        float headerFrac = GameScreen.headerHeight / totalWorldH;

        int vpX = viewport.getScreenX(), vpY = viewport.getScreenY();
        int vpW = viewport.getScreenWidth(), vpH = viewport.getScreenHeight();

        int headerPx = (int)(vpH * headerFrac);
        int headerBottom = vpY + vpH - headerPx;

        float btnH = headerPx - skipBtnMargin * 2f;
        float btnY = headerBottom + skipBtnMargin;
        float btnX = vpX + vpW - skipBtnWidth - skipBtnMargin;

        skipMoveBtnRect.set(btnX, btnY, skipBtnWidth, btnH);

        hudViewport.apply();
        shapeRenderer.setProjectionMatrix(hudViewport.getCamera().combined);

        Gdx.gl.glEnable(Gdx.gl.GL_BLEND);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(skipBtnActive);
        shapeRenderer.rect(btnX, btnY, skipBtnWidth, btnH);
        shapeRenderer.end();
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(skipBtnBorder);
        shapeRenderer.rect(btnX, btnY, skipBtnWidth, btnH);
        shapeRenderer.end();
        Gdx.gl.glDisable(Gdx.gl.GL_BLEND);

        layout.setText(menuFont, "Skip Turn");
        game.spriteBatch.setProjectionMatrix(hudViewport.getCamera().combined);
        game.spriteBatch.begin();
        menuFont.setColor(menuText);
        float tx = btnX + (skipBtnWidth - layout.width) * 0.5f;
        float ty = btnY + (btnH + layout.height) * 0.5f;
        menuFont.draw(game.spriteBatch, "Skip Turn", tx, ty);
        game.spriteBatch.end();
    }

    /**
     * Vykreslí plávajúce menu (útok/ukončiť).
     */
    public void drawFloatingMenu(AbstractUnit c) {
        hudViewport.update(Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), true);

        float worldCX = (c.getTileX() + 0.5f) * tileSizeScale;
        float worldTopY = (c.getTileY() + 1f) * tileSizeScale;

        int vpX = viewport.getScreenX(), vpY = viewport.getScreenY();
        int vpW = viewport.getScreenWidth(), vpH = viewport.getScreenHeight();
        float totalWorldH = GameScreen.mapHeight + GameScreen.headerHeight;

        float scaleX = vpW / viewport.getWorldWidth();
        float scaleY = vpH / totalWorldH;

        float screenCX = vpX + worldCX * scaleX;
        float screenTopY = vpY + (totalWorldH - worldTopY) * scaleY;
        float hudTileTop = Gdx.graphics.getHeight() - screenTopY;

        float panelBY = hudTileTop + menuOffset;
        float panelX = screenCX - menuWidth * 0.5f;
        panelX = Math.max(vpX + 2, Math.min(panelX, vpX + vpW - menuWidth - 2));
        if (panelBY + menuHeight > vpY + vpH) {
            float hudTileBottom = hudTileTop - (tileSizeScale * scaleY);
            panelBY = hudTileBottom - menuHeight - menuOffset;
        }

        float atkBtnY = panelBY + menuPaddingY;
        float endBtnY = atkBtnY + btnHeight + dividerGap;

        attackBtnRect.set(panelX, atkBtnY, menuWidth, btnHeight);
        endBtnRect.set(panelX, endBtnY, menuWidth, btnHeight);

        hudViewport.apply();
        shapeRenderer.setProjectionMatrix(hudViewport.getCamera().combined);

        Gdx.gl.glEnable(Gdx.gl.GL_BLEND);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(menuBg);
        shapeRenderer.rect(panelX, panelBY, menuWidth, menuHeight);
        shapeRenderer.setColor(attackBtnBg);
        shapeRenderer.rect(panelX, atkBtnY, menuWidth, btnHeight);
        shapeRenderer.setColor(endBtnBg);
        shapeRenderer.rect(panelX, endBtnY, menuWidth, btnHeight);
        shapeRenderer.end();

        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(divider);
        float divY = atkBtnY + btnHeight + dividerGap * 0.5f;
        shapeRenderer.line(panelX + 4, divY, panelX + menuWidth - 4, divY);
        shapeRenderer.setColor(menuBorder);
        shapeRenderer.rect(panelX, panelBY, menuWidth, menuHeight);
        shapeRenderer.end();
        Gdx.gl.glDisable(Gdx.gl.GL_BLEND);

        game.spriteBatch.setProjectionMatrix(hudViewport.getCamera().combined);
        game.spriteBatch.begin();
        menuFont.setColor(menuText);
        drawButtonLabel("Attack", panelX, atkBtnY, menuWidth, btnHeight);
        drawButtonLabel("End Turn", panelX, endBtnY, menuWidth, btnHeight);
        game.spriteBatch.end();
    }

    /**
     * Vykreslí menu produkcie továrne.
     *
     * @param factory továreň
     * @param playerGold zlato hráča
     * @param spawnBlocked je spawn blokovaný?
     */
    public void drawFactoryMenu(Building factory, int playerGold, boolean spawnBlocked) {
        hudViewport.update(Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), true);

        float worldCX = (factory.getTileX() + 0.5f) * tileSizeScale;
        float worldTopY = (factory.getTileY() + 1f) * tileSizeScale;

        int vpX = viewport.getScreenX(), vpY = viewport.getScreenY();
        int vpW = viewport.getScreenWidth(), vpH = viewport.getScreenHeight();
        float totalWorldH = GameScreen.mapHeight + GameScreen.headerHeight;

        float scaleX = vpW / viewport.getWorldWidth();
        float scaleY = vpH / totalWorldH;

        float screenCX = vpX + worldCX * scaleX;
        float screenTopY = vpY + (totalWorldH - worldTopY) * scaleY;
        float hudTileTop = Gdx.graphics.getHeight() - screenTopY;

        float panelBY = hudTileTop + menuOffset;
        float panelX = screenCX - factMenuWidth * 0.5f;
        panelX = Math.max(vpX + 2, Math.min(panelX, vpX + vpW - factMenuWidth - 2));
        if (panelBY + factMenuHeight > vpY + vpH) {
            float hudTileBottom = hudTileTop - (tileSizeScale * scaleY);
            panelBY = hudTileBottom - factMenuHeight - menuOffset;
        }

        float cancelY = panelBY + menuPaddingY;
        float rangedY = cancelY + btnHeight + dividerGap;
        float meleeY = rangedY + btnHeight + dividerGap;

        cancelBtnRect.set(panelX, cancelY, factMenuWidth, btnHeight);
        rangedBtnRect.set(panelX, rangedY, factMenuWidth, btnHeight);
        meleeBtnRect.set(panelX, meleeY, factMenuWidth, btnHeight);

        boolean canMelee = !spawnBlocked && playerGold >= ProductionHandler.MELEE_COST;
        boolean canRanged = !spawnBlocked && playerGold >= ProductionHandler.RANGED_COST;

        hudViewport.apply();
        shapeRenderer.setProjectionMatrix(hudViewport.getCamera().combined);

        Gdx.gl.glEnable(Gdx.gl.GL_BLEND);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(menuBg);
        shapeRenderer.rect(panelX, panelBY, factMenuWidth, factMenuHeight);
        shapeRenderer.setColor(canMelee ? meleeBtnBg : disabledBg);
        shapeRenderer.rect(panelX, meleeY, factMenuWidth, btnHeight);
        shapeRenderer.setColor(canRanged ? rangedBtnBg : disabledBg);
        shapeRenderer.rect(panelX, rangedY, factMenuWidth, btnHeight);
        shapeRenderer.setColor(cancelBtnBg);
        shapeRenderer.rect(panelX, cancelY, factMenuWidth, btnHeight);
        shapeRenderer.end();

        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(menuBorder);
        shapeRenderer.rect(panelX, panelBY, factMenuWidth, factMenuHeight);
        shapeRenderer.end();
        Gdx.gl.glDisable(Gdx.gl.GL_BLEND);

        game.spriteBatch.setProjectionMatrix(hudViewport.getCamera().combined);
        game.spriteBatch.begin();
        menuFont.setColor(canMelee ? menuText : disabledText);
        drawButtonLabel("Melee " + ProductionHandler.MELEE_COST + "g", panelX, meleeY, factMenuWidth, btnHeight);
        menuFont.setColor(canRanged ? menuText : disabledText);
        drawButtonLabel("Ranged " + ProductionHandler.RANGED_COST + "g", panelX, rangedY, factMenuWidth, btnHeight);
        menuFont.setColor(menuText);
        drawButtonLabel("Cancel", panelX, cancelY, factMenuWidth, btnHeight);

        if (spawnBlocked) {
            menuFont.setColor(new Color(1f, 0.4f, 0.4f, 1f));
            layout.setText(menuFont, "No free tile!");
            menuFont.draw(game.spriteBatch, "No free tile!", panelX + (factMenuWidth - layout.width) * 0.5f,
                meleeY + btnHeight + menuPaddingY + layout.height);
        }

        game.spriteBatch.end();
    }

    /**
     * Vykreslí štítok ťahu a zlata.
     */
    public void drawTurnLabel(Player currentPlayer, int currentPlayerIndex) {
        hudViewport.update(Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), true);
        hudViewport.apply();

        String name = currentPlayerIndex < teamNames.length ? teamNames[currentPlayerIndex] : "Player " + (currentPlayerIndex + 1);
        String label = name + "'s Turn";

        float totalWorldH = GameScreen.mapHeight + GameScreen.headerHeight;
        float headerFrac = GameScreen.headerHeight / totalWorldH;

        int vpX = viewport.getScreenX(), vpY = viewport.getScreenY();
        int vpW = viewport.getScreenWidth(), vpH = viewport.getScreenHeight();

        int headerPx = (int)(vpH * headerFrac);
        int headerBottom = vpY + vpH - headerPx;

        float textX = vpX + tileSizeScale * vpW / viewport.getWorldWidth() * 0.4f;

        layout.setText(turnFont, label);
        float turnLabelY = headerBottom + headerPx * 0.72f + layout.height * 0.5f;

        String goldLabel = currentPlayer.getGold() + " g";
        layout.setText(menuFont, goldLabel);
        float goldLabelY = headerBottom + headerPx * 0.30f + layout.height * 0.5f;

        game.spriteBatch.setProjectionMatrix(hudViewport.getCamera().combined);
        game.spriteBatch.begin();

        turnFont.setColor(currentPlayer.color);
        turnFont.draw(game.spriteBatch, label, textX, turnLabelY);

        menuFont.setColor(new Color(1f, 0.85f, 0.25f, 1f));
        menuFont.draw(game.spriteBatch, goldLabel, textX, goldLabelY);

        if (lastAction != null && !lastAction.isEmpty()) {
            layout.setText(menuFont, lastAction);
            float cx = vpX + vpW * 0.5f - layout.width * 0.5f;
            float cy = headerBottom + (headerPx + layout.height) / 2f;
            menuFont.setColor(new Color(0.75f, 0.75f, 0.75f, 1f));
            menuFont.draw(game.spriteBatch, lastAction, cx, cy);
        }

        game.spriteBatch.end();
    }

    /**
     * Nastaví poslednú akciu.
     */
    public void setLastAction(String text) { this.lastAction = text; }

    /** Vykreslí štítok tlačidla. */
    private void drawButtonLabel(String text, float btnX, float btnY, float btnW, float btnH) {
        layout.setText(menuFont, text);
        float tx = btnX + btnPaddingX;
        float ty = btnY + (btnH + layout.height) * 0.5f;
        menuFont.draw(game.spriteBatch, text, tx, ty);
    }

    /**
     * Vráti obdĺžnik tlačidla útoku.
     */
    public Rectangle getAttackBtnRect() {
        return attackBtnRect;
    }

    /**
     * Vráti obdĺžnik tlačidla ukončenia.
     */
    public Rectangle getEndBtnRect() {
        return endBtnRect; }

    /**
     * Vráti obdĺžnik tlačidla preskočenia.
     */
    public Rectangle getSkipMoveBtnRect() { return skipMoveBtnRect; }

    /**
     * Vráti obdĺžnik tlačidla bojovníka.
     */
    public Rectangle getMeleeBtnRect() {
        return meleeBtnRect;
    }

    /**
     * Vráti obdĺžnik tlačidla lukostrelca.
     */
    public Rectangle getRangedBtnRect() {
        return rangedBtnRect;
    }

    /**
     * Vráti obdĺžnik tlačidla zrušenia
     */
    public Rectangle getCancelBtnRect() {
        return cancelBtnRect;
    }

    /** Uvoľní zdroje. */
    @Override
    public void dispose() {
        turnFont.dispose();
        menuFont.dispose();
    }
}
