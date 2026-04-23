package io.github.xgaald;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.renderers.OrthogonalTiledMapRenderer;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;

import java.util.List;

/**
 * Vykresľuje celú hru.
 */
public class GameRenderer implements Disposable {

    /** Farba pozadia hlavičky. */
    private static final Color headerBg = new Color(0f, 0f, 0f, 1f);

    /** Farba pozadia HP baru. */
    private static final Color hpBarBg = new Color(0.15f, 0.15f, 0.15f, 0.85f);

    /** Farba plného HP baru. */
    private static final Color hpBarFull = new Color(0.15f, 0.80f, 0.20f, 1f);

    /** Farba nízkeho HP baru. */
    private static final Color hpBarLow = new Color(0.85f, 0.20f, 0.10f, 1f);

    /** Farba stredného HP baru. */
    private static final Color hpBarMid = new Color(0.90f, 0.70f, 0.05f, 1f);

    /** Výška HP baru. */
    private static final float hpBarHeight = 0.10f;

    /** Odsadenie HP baru. */
    private static final float hpBarPad = 0.05f;

    /** Zvýraznenie aktívnej továrne. */
    private static final Color factoryHighlight = new Color(1f, 0.85f, 0.1f, 0.85f);

    private final Main game;
    private final FitViewport viewport;
    private final OrthogonalTiledMapRenderer mapRenderer;
    private final ShapeRenderer shapeRenderer;
    private final float tileSizeScale;

    private final TileOverlayRenderer overlayRenderer;
    private final HudRenderer hudRenderer;
    private final BuildingManager buildingManager;

    /**
     * Vytvorí renderer hry.
     *
     * @param game hlavná trieda
     * @param viewport viewport
     * @param tiledMap mapa
     * @param spriteScale mierka spritov
     * @param tileSizeScale veľkosť dlaždice
     * @param moveRange rozsah pohybu
     * @param moveCosts ceny pohybu
     * @param buildingManager správca budov
     */
    public GameRenderer(Main game, FitViewport viewport, TiledMap tiledMap, float spriteScale, float tileSizeScale,
                        int moveRange, int[][] moveCosts, BuildingManager buildingManager) {
        this.game = game;
        this.viewport = viewport;
        this.tileSizeScale = tileSizeScale;
        this.buildingManager = buildingManager;

        mapRenderer = new OrthogonalTiledMapRenderer(tiledMap, spriteScale);
        shapeRenderer = new ShapeRenderer();

        overlayRenderer = new TileOverlayRenderer(viewport, shapeRenderer, tileSizeScale, moveRange, moveCosts);
        hudRenderer = new HudRenderer(game, viewport, shapeRenderer, tileSizeScale);
    }

    /**
     * Vykreslí všetky herné prvky.
     *
     * @param characters the characters
     * @param currentPlayerIndex the current player index
     * @param selectedCharacter the selected character
     * @param phase the phase
     * @param pendingActionChar the pending action char
     * @param pendingMoveTarget the pending move target
     * @param activeFactory the active factory
     */
    public void draw(Player[] players, List<AbstractUnit> characters, int currentPlayerIndex, AbstractUnit selectedCharacter,
                     GameInput.Phase phase, AbstractUnit pendingActionChar, int[] pendingMoveTarget, Building activeFactory) {

        ScreenUtils.clear(Color.BLACK);

        viewport.apply();
        mapRenderer.setView(viewport.getCamera().combined, 0, 0, viewport.getWorldWidth(), GameScreen.mapHeight);
        mapRenderer.render();

        game.spriteBatch.setProjectionMatrix(viewport.getCamera().combined);
        game.spriteBatch.begin();
        buildingManager.drawSprites(game.spriteBatch);
        game.spriteBatch.end();

        Gdx.gl.glEnable(Gdx.gl.GL_BLEND);
        buildingManager.drawOverlays(shapeRenderer, viewport);

        if (phase == GameInput.Phase.factoryPhase && activeFactory != null) {
            shapeRenderer.setProjectionMatrix(viewport.getCamera().combined);
            shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
            shapeRenderer.setColor(factoryHighlight);
            shapeRenderer.rect(activeFactory.getTileX() * tileSizeScale, activeFactory.getTileY() * tileSizeScale, tileSizeScale, tileSizeScale);
            shapeRenderer.end();
        }

        if (phase == GameInput.Phase.movePhase && selectedCharacter != null) {
            overlayRenderer.drawMoveRange(selectedCharacter, characters, players[currentPlayerIndex].color);
            if (pendingMoveTarget != null) {
                overlayRenderer.drawPendingMove(selectedCharacter, pendingMoveTarget[0], pendingMoveTarget[1],
                    players[currentPlayerIndex], characters);
            }
        }
        if (phase == GameInput.Phase.attackPhase && pendingActionChar != null) {
            overlayRenderer.drawAttackRange(pendingActionChar, players[currentPlayerIndex], characters);
        }
        Gdx.gl.glDisable(Gdx.gl.GL_BLEND);

        drawSprites(players, characters);

        Gdx.gl.glEnable(Gdx.gl.GL_BLEND);
        drawHpBars(characters);
        Gdx.gl.glDisable(Gdx.gl.GL_BLEND);

        drawHeaderBackground();
        if (phase == GameInput.Phase.movePhase || phase == GameInput.Phase.factoryPhase) {
            hudRenderer.drawSkipMoveButton(selectedCharacter != null);
        }
        if (phase == GameInput.Phase.menuPhase && pendingActionChar != null) {
            hudRenderer.drawFloatingMenu(pendingActionChar);
        }
        if (phase == GameInput.Phase.factoryPhase && activeFactory != null) {
            boolean spawnBlocked = buildingManager.findSpawnTile(activeFactory, characters, mapBorderX(), mapBorderY()) == null;
            hudRenderer.drawFactoryMenu(activeFactory, players[currentPlayerIndex].getGold(), spawnBlocked);
        }
        hudRenderer.drawTurnLabel(players[currentPlayerIndex], currentPlayerIndex);
    }

    /** Vykreslí sprity jednotiek. */
    private void drawSprites(Player[] players, List<AbstractUnit> allCharacters) {
        game.spriteBatch.setProjectionMatrix(viewport.getCamera().combined);
        game.spriteBatch.begin();
        for (Player p : players) p.draw(game.spriteBatch);
        for (AbstractUnit c : allCharacters) {
            boolean owned = false;
            for (Player p : players) {
                if (p.ownsUnit(c)) { owned = true; break; }
            }
            if (!owned) c.draw(game.spriteBatch);
        }
        game.spriteBatch.end();
    }

    /** Vykreslí HP bary. */
    private void drawHpBars(List<AbstractUnit> characters) {
        float barH = tileSizeScale * hpBarHeight;
        float pad = tileSizeScale * hpBarPad;
        float barW = tileSizeScale - pad * 2f;

        shapeRenderer.setProjectionMatrix(viewport.getCamera().combined);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        for (AbstractUnit c : characters) {
            if (c.getMaxHp() <= 0) continue;
            float bx = c.getTileX() * tileSizeScale + pad;
            float by = c.getTileY() * tileSizeScale - barH - pad * 0.5f;
            shapeRenderer.setColor(hpBarBg);
            shapeRenderer.rect(bx, by, barW, barH);
            float frac = (float) c.getCurrentHp() / c.getMaxHp();
            Color barColor = frac > 0.5f ? hpBarFull : (frac > 0.25f ? hpBarMid : hpBarLow);
            shapeRenderer.setColor(barColor);
            shapeRenderer.rect(bx, by, barW * frac, barH);
        }
        shapeRenderer.end();
    }

    /**
     * Môže sa jednotka pohnúť na dlaždicu?
     */
    public boolean canMoveTo(AbstractUnit selected, int tx, int ty, List<AbstractUnit> characters) {
        return overlayRenderer.isReachable(selected, tx, ty, characters);
    }

    /** Vykreslí pozadie hlavičky. */
    private void drawHeaderBackground() {
        shapeRenderer.setProjectionMatrix(viewport.getCamera().combined);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(headerBg);
        shapeRenderer.rect(0, GameScreen.mapHeight, viewport.getWorldWidth(), GameScreen.headerHeight);
        shapeRenderer.end();
    }

    /** Vráti hranicu mapy X. */
    private int mapBorderX() {
        return (int)(viewport.getWorldWidth() / tileSizeScale) - 1;
    }

    /** Vráti hranicu mapy Y. */
    private int mapBorderY() {
        return (int)(GameScreen.mapHeight / tileSizeScale) - 1;
    }

    /**
     * Vráti renderer HUD.
     */
    public HudRenderer getHudRenderer() {
        return hudRenderer;
    }

    /** Uvoľní zdroje. */
    @Override
    public void dispose() {
        mapRenderer.dispose();
        shapeRenderer.dispose();
        hudRenderer.dispose();
    }
}
