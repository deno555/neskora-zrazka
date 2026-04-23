package io.github.xgaald;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.maps.tiled.TmxMapLoader;
import com.badlogic.gdx.utils.viewport.FitViewport;
import io.github.xgaald.events.EventBus;
import io.github.xgaald.events.EventPayload;
import io.github.xgaald.serialization.GameState;
import io.github.xgaald.units.HumanMelee;
import io.github.xgaald.units.HumanRange;
import io.github.xgaald.units.HeroStatue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.logging.Logger;

/**
 * Hlavná obrazovka hry. Prepája všetky subsystémy.
 */
public class GameScreen extends BaseScreen {

    private static final Logger gameScreenLog = Logger.getLogger(GameScreen.class.getName());

    /**
     * Mierka spritov.
     */
    static final float spriteScale = 1f / 16f;

    /**
     * Veľkosť dlaždice v pixeloch.
     */
    static final int tileSize = 16;

    /**
     * Veľkosť dlaždice vo svetových jednotkách.
     */
    static final float tileSizeScale = tileSize * spriteScale;

    /**
     * Rozsah pohybu.
     */
    static final int moveRange = 5;

    /**
     * Výška hlavičky v dlaždiciach.
     */
    static final float headerTiles = 2;

    /**
     * Výška hlavičky.
     */
    static final float headerHeight = headerTiles * tileSizeScale;

    /**
     * Šírka mapy.
     */
    static final float mapWidth = 32f;

    /**
     * Výška mapy.
     */
    static final float mapHeight = 16f;

    /** Súbor pre uloženie hry. */
    private static final File SAVE_FILE = new File("savegame.dat");

    private final TiledMap tiledMap;

    private final Player[] players;
    private final List<AbstractUnit> allUnits;
    private final BuildingManager buildingManager;

    private final EventBus<EventPayload> eventBus = new EventBus<>();

    private final GameRenderer renderer;
    private final GameInput input;


    /**
     * Vytvorí obrazovku hry.
     *
     * @param game      hlavná trieda
     * @param mapPath   cesta k mape
     * @param numHumans počet ľudských hráčov
     * @param numBots   počet botov
     */
    public GameScreen(Main game, String mapPath, int numHumans, int numBots) {
        super(game, mapWidth, mapHeight + headerHeight);

        tiledMap = new TmxMapLoader().load(mapPath);

        HumanMelee.loadAssets();
        HumanRange.loadAssets();
        HeroStatue.loadAssets();

        int tilesX = (int)(mapWidth / tileSizeScale);
        int tilesY = (int)(mapHeight / tileSizeScale);
        int[][] moveCosts = new int[tilesX][tilesY];

        TiledMapTileLayer baseLayer = (TiledMapTileLayer) tiledMap.getLayers().get(0);
        for (int x = 0; x < tilesX; x++) {
            for (int y = 0; y < tilesY; y++) {
                TiledMapTileLayer.Cell cell = baseLayer.getCell(x, y);
                if (cell != null && cell.getTile() != null) {
                    Object prop = cell.getTile().getProperties().get("moveCost");
                    if (prop != null) {
                        try { moveCosts[x][y] = Integer.parseInt(prop.toString()); }
                        catch (NumberFormatException e) { moveCosts[x][y] = 1; }
                    } else moveCosts[x][y] = 1;
                } else moveCosts[x][y] = 1;
            }
        }

        int borderX = tilesX - 1, borderY = tilesY - 1;

        int[][] corners = {
            {0, 0, +1, +1},
            {borderX, 0, -1, +1},
            {0, borderY, +1, -1},
            {borderX, borderY, -1, -1},
        };

        int numTeams = numHumans + numBots;
        players = new Player[numTeams];
        boolean[][] occupied = new boolean[tilesX][tilesY];

        for (int i = 0; i < numTeams; i++) {
            players[i] = new Player(i);
            int cx = corners[i][0], cy = corners[i][1];
            int xDir = corners[i][2], yDir = corners[i][3];

            HeroStatue statue = players[i].addStatue(tileSizeScale);
            statue.snapToTile(cx + xDir, cy + yDir, borderX, borderY, tileSizeScale);
            markOccupied(occupied, statue.getTileX(), statue.getTileY(), tilesX, tilesY);

            HumanMelee melee = players[i].addMelee(tileSizeScale);
            melee.snapToTile(cx, cy, borderX, borderY, tileSizeScale);
            markOccupied(occupied, melee.getTileX(), melee.getTileY(), tilesX, tilesY);

            HumanRange ranged = players[i].addRanged(tileSizeScale);
            ranged.snapToTile(cx + xDir * 2, cy, borderX, borderY, tileSizeScale);
            markOccupied(occupied, ranged.getTileX(), ranged.getTileY(), tilesX, tilesY);
        }

        allUnits = new ArrayList<>();
        for (Player p : players) allUnits.addAll(p.getUnits());

        int[][] activeCorners = new int[numTeams][4];
        for (int i = 0; i < numTeams; i++) activeCorners[i] = corners[i];

        buildingManager = new BuildingManager(baseLayer, moveCosts, occupied, activeCorners,
            tilesX, tilesY, numTeams, tileSizeScale, new Random());

        renderer = new GameRenderer(game, viewport, tiledMap, spriteScale, tileSizeScale, moveRange, moveCosts, buildingManager);

        input = new GameInput(game, viewport, players, allUnits, this,
            tileSizeScale, moveRange, buildingManager, numHumans, eventBus);
        input.setRenderer(renderer);

        GameState existing = GameState.loadFrom(SAVE_FILE);
        if (existing != null) {
            gameScreenLog.info("Resumed from saved state: turn " + existing.turnNumber + ", player " + existing.currentPlayerIndex);
        } else {
            buildSnapshot(0).saveTo(SAVE_FILE);
            gameScreenLog.info("No save found — initial state written to " + SAVE_FILE.getName());
        }

        gameScreenLog.info("GameScreen initialized: " + numHumans + " humans, " + numBots + " bots");
    }

    /** Spracuje vstup. */
    @Override
    protected void handleInput() {
        input.process();
    }

    /** Vykreslí obsah obrazovky. */
    @Override
    protected void drawContents() {
        renderer.draw(players, allUnits,
            input.getCurrentPlayerIndex(),
            input.getSelectedUnit(),
            input.getPhase(),
            input.getPendingActionUnit(),
            input.getPendingMoveTarget(),
            input.getActiveFactory()
        );
    }

    /** Vráti farbu pozadia. */
    @Override
    protected Color backgroundColor() { return Color.BLACK; }

    /**
     * Vytvorí snímok stavu hry.
     */
    public GameState buildSnapshot(int turnNumber) {
        GameState gs = new GameState(input.getCurrentPlayerIndex(), turnNumber);
        for (Player p : players) {
            gs.players.add(new GameState.PlayerSnapshot(p.getTeamIndex(), p.getGold()));
            for (AbstractUnit u : p.getUnits()) {
                gs.units.add(new GameState.UnitSnapshot(
                    u.getUnitTypeName(), p.getTeamIndex(),
                    u.getTileX(), u.getTileY(),
                    u.getCurrentHp(), u.getMaxHp()));
            }
        }
        for (Building b : buildingManager.getBuildings()) {
            gs.buildings.add(new GameState.BuildingSnapshot(
                b.getTileX(), b.getTileY(),
                b.getType().name(), b.getOwnerIndex()));
        }
        return gs;
    }

    /** Označí dlaždicu ako obsadenú. */
    private static void markOccupied(boolean[][] grid, int tx, int ty, int w, int h) {
        if (tx >= 0 && tx < w && ty >= 0 && ty < h) grid[tx][ty] = true;
    }

    @Override public void show() {}

    @Override
    public void render(float delta) {
        handleInput();
        drawContents();
    }

    @Override
    public void resize(int w, int h) { viewport.update(w, h, true); }

    @Override
    public void dispose() {
        super.dispose();
        tiledMap.dispose();
        renderer.dispose();
        buildingManager.dispose();
        HumanMelee.disposeAssets();
        HumanRange.disposeAssets();
        HeroStatue.disposeAssets();
    }
}
