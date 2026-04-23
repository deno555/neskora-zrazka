package io.github.xgaald;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.Viewport;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Spravuje budovy na mape.
 */
public class BuildingManager implements Disposable {

    /** Pixelová veľkosť dlaždice v sprite liste. */
    private static final int tilePx = 16;

    /** Maximálna vzdialenosť pre garanciu továrne. */
    private static final int factoryGuaranteeRange = 4;

    /** Konštanta pre vážený výber stredu mapy. */
    private static final float centerBias = 3.0f;

    /** Zoznam všetkých budov. */
    private final List<Building> buildings = new ArrayList<>();

    /** Textúra so spritmi budov. */
    private final Texture sheet;

    /** Veľkosť dlaždice vo svetových jednotkách. */
    private final float tileSizeScale;

    /** Sprite regióny pre každý typ budovy. */
    private final TextureRegion[] regions = new TextureRegion[3];

    /** Uložená mriežka cien pohybu. */
    private int[][] cachedMoveCosts;


    /**
     * Načíta budovy a vygeneruje ich na mape.
     *
     * @param baseLayer vrstva zeme
     * @param moveCosts mriežka cien pohybu
     * @param occupiedTiles obsadené dlaždice
     * @param spawnCorners rohové pozície hráčov
     * @param tilesX šírka mapy
     * @param tilesY výška mapy
     * @param numPlayers počet hráčov
     * @param tileSizeScale veľkosť dlaždice
     * @param rng generátor náhodných čísel
     */
    public BuildingManager(TiledMapTileLayer baseLayer, int[][] moveCosts, boolean[][] occupiedTiles, int[][] spawnCorners,
        int tilesX, int tilesY, int numPlayers, float tileSizeScale, Random rng) {

        this.tileSizeScale = tileSizeScale;
        this.cachedMoveCosts = moveCosts;

        sheet = new Texture("buildings.png");
        for (int col = 0; col < 3; col++) {
            regions[col] = new TextureRegion(sheet, col * tilePx, 0, tilePx, tilePx);
        }

        boolean[][] usedByBuilding = new boolean[tilesX][tilesY];

        // 1. Načíta ručne umiestnené budovy.
        for (int x = 0; x < tilesX; x++) {
            for (int y = 0; y < tilesY; y++) {
                TiledMapTileLayer.Cell cell = baseLayer.getCell(x, y);
                if (cell == null || cell.getTile() == null) continue;
                Object prop = cell.getTile().getProperties().get("building");
                if (prop == null) continue;

                Building.Type type = parseBuildingType(prop.toString());
                if (type == null) continue;

                buildings.add(makeBuilding(x, y, type));
                usedByBuilding[x][y] = true;
            }
        }

        // 2. Zakázaná zóna okolo spawnov.
        boolean[][] forbidden = copyGrid(occupiedTiles, tilesX, tilesY);
        for (int[] corner : spawnCorners) {
            int cx = corner[0], cy = corner[1];
            for (int dx = -1; dx <= 2; dx++) {
                for (int dy = -1; dy <= 2; dy++) {
                    int fx = cx + dx, fy = cy + dy;
                    if (inBounds(fx, fy, tilesX, tilesY)) forbidden[fx][fy] = true;
                }
            }
        }

        // 3. Zoznam vhodných dlaždíc.
        float cx2 = (tilesX - 1) * 0.5f;
        float cy2 = (tilesY - 1) * 0.5f;
        float maxDist = (float) Math.sqrt(cx2 * cx2 + cy2 * cy2);
        if (maxDist < 0.001f) maxDist = 1f;

        List<int[]> candidates = new ArrayList<>();
        List<Float> weights = new ArrayList<>();
        float totalWeight = 0f;

        for (int x = 0; x < tilesX; x++) {
            for (int y = 0; y < tilesY; y++) {
                if (forbidden[x][y]) continue;
                if (usedByBuilding[x][y]) continue;
                if (moveCosts[x][y] != 1) continue;
                TiledMapTileLayer.Cell cell = baseLayer.getCell(x, y);
                if (cell == null || cell.getTile() == null) continue;

                float dx = x - cx2;
                float dy = y - cy2;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                float w = (float) Math.exp(-centerBias * (dist / maxDist));

                candidates.add(new int[]{x, y});
                weights.add(w);
                totalWeight += w;
            }
        }

        // 4. Náhodný výber s váhami.
        int minCount = numPlayers;
        int maxCount = Math.max(minCount + 1, numPlayers * 3);
        int range = maxCount - minCount;
        int count = candidates.isEmpty() ? 0 : Math.min(minCount + rng.nextInt(Math.max(1, range)), candidates.size());

        Building.Type[] types = Building.Type.values();

        for (int i = 0; i < count && !candidates.isEmpty(); i++) {
            int picked = weightedPick(weights, totalWeight, rng);
            int[] pos = candidates.get(picked);
            Building.Type type = types[rng.nextInt(types.length)];
            buildings.add(makeBuilding(pos[0], pos[1], type));
            usedByBuilding[pos[0]][pos[1]] = true;

            totalWeight -= weights.get(picked);
            candidates.remove(picked);
            weights.remove(picked);
        }

        // 5. Garancia továrne pri soche každého hráča.
        for (int p = 0; p < numPlayers; p++) {
            int cornerX = spawnCorners[p][0];
            int cornerY = spawnCorners[p][1];
            int xDir = spawnCorners[p][2];
            int yDir = spawnCorners[p][3];
            int sx = cornerX + xDir;
            int sy = cornerY + yDir;

            boolean hasNearbyFactory = false;
            for (Building b : buildings) {
                if (b.type == Building.Type.FACTORY && manhattanDist(b.tileX, b.tileY, sx, sy) <= factoryGuaranteeRange) {
                    hasNearbyFactory = true;
                    break;
                }
            }
            if (hasNearbyFactory) continue;

            int[] best = null;
            int bestDist = Integer.MAX_VALUE;
            for (int x = 0; x < tilesX; x++) {
                for (int y = 0; y < tilesY; y++) {
                    if (forbidden[x][y]) continue;
                    if (usedByBuilding[x][y]) continue;
                    if (moveCosts[x][y] != 1) continue;
                    TiledMapTileLayer.Cell cell = baseLayer.getCell(x, y);
                    if (cell == null || cell.getTile() == null) continue;
                    int d = manhattanDist(x, y, sx, sy);
                    if (d < bestDist) { bestDist = d; best = new int[]{x, y}; }
                }
            }
            if (best != null) {
                buildings.add(makeBuilding(best[0], best[1], Building.Type.FACTORY));
                usedByBuilding[best[0]][best[1]] = true;
            }
        }
    }

    /** Spracuje vlastnosť dlaždice na typ budovy. */
    private static Building.Type parseBuildingType(String raw) {
        switch (raw.trim().toLowerCase()) {
            case "abandoned":
                return Building.Type.ABANDONED;
            case "factory":
                return Building.Type.FACTORY;
            case "intact":
                return Building.Type.INTACT;
            default:
                return null;
        }
    }

    /** Vyberie index podľa váh. */
    private static int weightedPick(List<Float> weights, float total, Random rng) {
        float r = rng.nextFloat() * total;
        float cumulative = 0f;
        for (int i = 0; i < weights.size(); i++) {
            cumulative += weights.get(i);
            if (r <= cumulative) return i;
        }
        return weights.size() - 1;
    }

    /** Vytvorí budovu na pozícii. */
    private Building makeBuilding(int tx, int ty, Building.Type type) {
        return new Building(tx, ty, type, regions[type.ordinal()], tileSizeScale);
    }

    /** Vráti Manhattan vzdialenosť. */
    private static int manhattanDist(int x1, int y1, int x2, int y2) {
        return Math.abs(x1 - x2) + Math.abs(y1 - y2);
    }

    /** Skontroluje, či je pozícia v mape. */
    private static boolean inBounds(int x, int y, int w, int h) {
        return x >= 0 && x < w && y >= 0 && y < h;
    }

    /** Skopíruje boolean mriežku. */
    private static boolean[][] copyGrid(boolean[][] src, int w, int h) {
        boolean[][] copy = new boolean[w][h];
        for (int x = 0; x < w; x++) System.arraycopy(src[x], 0, copy[x], 0, h);
        return copy;
    }

    /**
     * Vráti budovu na dlaždici.
     */
    public Building getBuildingAt(int tx, int ty) {
        for (Building b : buildings) {
            if (b.tileX == tx && b.tileY == ty) return b;
        }
        return null;
    }

    /**
     * Vráti zoznam všetkých budov.
     */
    public List<Building> getBuildings() { return buildings; }

    /**
     * Vráti mriežku cien pohybu.
     */
    public int[][] getMoveCostsSnapshot(int tilesX, int tilesY) {
        if (cachedMoveCosts != null && cachedMoveCosts.length == tilesX && cachedMoveCosts[0].length == tilesY) {
            return cachedMoveCosts;
        }
        int[][] fallback = new int[tilesX][tilesY];
        for (int x = 0; x < tilesX; x++)
            for (int y = 0; y < tilesY; y++)
                fallback[x][y] = 1;
        return fallback;
    }

    /**
     * Aktualizuje zajatie budov podľa stojacich jednotiek.
     */
    public void updateCapture(List<AbstractUnit> allCharacters, Player[] players) {
        for (Building b : buildings) {
            for (AbstractUnit c : allCharacters) {
                if (c.getTileX() != b.tileX || c.getTileY() != b.tileY) continue;
                int charOwner = findOwnerIndex(c, players);
                if (charOwner >= 0 && charOwner != b.ownerIndex) {
                    b.capture(charOwner, players[charOwner].color);
                }
                break;
            }
        }
    }

    /** Nájde index vlastníka jednotky. */
    private static int findOwnerIndex(AbstractUnit c, Player[] players) {
        for (int i = 0; i < players.length; i++) {
            if (players[i].ownsUnit(c)) return i;
        }
        return -1;
    }

    /**
     * Pridá príjem z budov hráčovi.
     */
    public int grantIncome(Player player) {
        int total = 0;
        for (Building b : buildings) {
            if (b.ownerIndex == player.getTeamIndex()) {
                total += b.type.incomePerTurn;
            }
        }
        if (total > 0) player.addGold(total);
        return total;
    }

    /**
     * Skontroluje, či má továreň voľné miesto na spawn.
     *
     * @param allCharacters the all characters
     * @param maxX the max x
     * @param maxY  the max y
     * @return the boolean
     */
    public boolean hasAdjacentEmptyTile(Building factory, List<AbstractUnit> allCharacters, int maxX, int maxY) {
        return findSpawnTile(factory, allCharacters, maxX, maxY) != null;
    }

    /**
     * Nájde voľnú dlaždicu pri továrni.
     */
    public int[] findSpawnTile(Building factory, List<AbstractUnit> allCharacters, int maxX, int maxY) {
        int[][] dirs = {{1,0},{-1,0},{0,1},{0,-1}};
        for (int[] d : dirs) {
            int nx = factory.tileX + d[0];
            int ny = factory.tileY + d[1];
            if (nx < 0 || nx > maxX || ny < 0 || ny > maxY) continue;

            boolean occupied = false;
            for (AbstractUnit c : allCharacters) {
                if (c.getTileX() == nx && c.getTileY() == ny) {
                    occupied = true;
                    break;
                }
            }
            if (!occupied) return new int[]{nx, ny};
        }
        return null;
    }

    /**
     * Vykreslí všetky budovy.
     */
    public void drawSprites(SpriteBatch batch) {
        for (Building b : buildings) b.draw(batch);
        batch.setColor(Color.WHITE);
    }

    /**
     * Vykreslí farebné prekrytia vlastnených budov.
     */
    public void drawOverlays(ShapeRenderer sr, Viewport viewport) {
        boolean anyOwned = false;
        for (Building b : buildings) { if (b.hasOwner()) { anyOwned = true; break; } }
        if (!anyOwned) return;

        sr.setProjectionMatrix(viewport.getCamera().combined);
        sr.begin(ShapeRenderer.ShapeType.Filled);
        for (Building b : buildings) {
            Color ov = b.getOverlayColor();
            if (ov == null) continue;
            sr.setColor(ov);
            sr.rect(b.tileX * tileSizeScale, b.tileY * tileSizeScale, tileSizeScale, tileSizeScale);
        }
        sr.end();
    }

    /** Uvoľní textúru. */
    @Override
    public void dispose() {
        sheet.dispose();
    }
}
