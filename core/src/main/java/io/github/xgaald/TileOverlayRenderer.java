package io.github.xgaald;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.viewport.FitViewport;

import java.util.*;

/**
 * Vykresľuje vizuálne prekrytia dlaždíc (pohyb, útok).
 */
public class TileOverlayRenderer {

    /** Farba okraja vybranej jednotky. */
    private static final Color selectedOutline = new Color(1f, 0.85f, 0f, 0.9f);

    /** Farba výplne cesty. */
    private static final Color pathFill = new Color(1f, 1f, 0.25f, 0.35f);

    /** Farba okraja cesty. */
    private static final Color pathOutline = new Color(1f, 1f, 0.25f, 0.85f);

    /** Farba výplne potvrdenia cieľa. */
    private static final Color targetConfirmFill = new Color(0.2f, 0.9f, 0.3f, 0.40f);

    /** Farba okraja potvrdenia cieľa. */
    private static final Color targetConfirmOutline = new Color(0.2f, 1f, 0.3f, 1f);

    /** Farba výplne útoku. */
    private static final Color attackFill = new Color(1f, 0.15f, 0.15f, 0.22f);

    /** Farba okraja útoku. */
    private static final Color attackOutline = new Color(1f, 0.2f, 0.2f, 0.85f);

    /** Farba výplne cieľa. */
    private static final Color targetFill = new Color(1f, 0f, 0f, 0.45f);

    /** Farba okraja cieľa. */
    private static final Color targetOutline = new Color(1f, 0.6f, 0f, 1f);

    /** Farba výplne náhľadu útoku. */
    private static final Color previewAttackFill = new Color(1f, 0.45f, 0.1f, 0.18f);

    /** Farba okraja náhľadu útoku. */
    private static final Color previewAttackOutline = new Color(1f, 0.55f, 0.1f, 0.70f);

    /** Farba výplne náhľadu cieľa. */
    private static final Color previewTargetFill = new Color(1f, 0.25f, 0.0f, 0.38f);

    /** Farba okraja náhľadu cieľa. */
    private static final Color previewTargetOutline = new Color(1f, 0.55f, 0.1f, 0.85f);

    private final FitViewport viewport;
    private final ShapeRenderer shapeRenderer;
    private final float tileSizeScale;
    private final int moveRange;
    private final int[][] moveCosts;

    /**
     * Vytvorí renderer prekrytí.
     *
     * @param viewport viewport
     * @param shapeRenderer renderer tvarov
     * @param tileSizeScale veľkosť dlaždice
     * @param moveRange rozsah pohybu
     * @param moveCosts ceny pohybu
     */
    public TileOverlayRenderer(FitViewport viewport, ShapeRenderer shapeRenderer, float tileSizeScale, int moveRange, int[][] moveCosts) {
        this.viewport = viewport;
        this.shapeRenderer = shapeRenderer;
        this.tileSizeScale = tileSizeScale;
        this.moveRange = moveRange;
        this.moveCosts = moveCosts;
    }

    /**
     * Vykreslí rozsah pohybu.
     */
    public void drawMoveRange(AbstractUnit selected, List<AbstractUnit> characters, Color teamColor) {
        int maxX = mapBorderX();
        int maxY = mapBorderY();
        shapeRenderer.setProjectionMatrix(viewport.getCamera().combined);

        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        forEachReachableTile(selected, maxX, maxY, characters, (tx, ty) -> {
            shapeRenderer.setColor(withAlpha(teamColor, 0.25f));
            shapeRenderer.rect(tx * tileSizeScale, ty * tileSizeScale, tileSizeScale, tileSizeScale);
        });
        shapeRenderer.end();

        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        forEachReachableTile(selected, maxX, maxY, characters, (tx, ty) -> {
            shapeRenderer.setColor(withAlpha(teamColor, 0.90f));
            shapeRenderer.rect(tx * tileSizeScale, ty * tileSizeScale, tileSizeScale, tileSizeScale);
        });
        shapeRenderer.setColor(selectedOutline);
        shapeRenderer.rect(selected.getTileX() * tileSizeScale, selected.getTileY() * tileSizeScale, tileSizeScale, tileSizeScale);
        shapeRenderer.end();
    }

    /**
     * Vykreslí čakajúci pohyb.
     */
    public void drawPendingMove(AbstractUnit selected, int targetX, int targetY, Player currentTeam, List<AbstractUnit> characters) {
        List<int[]> path = findPath(selected.getTileX(), selected.getTileY(), targetX, targetY, selected, characters);

        shapeRenderer.setProjectionMatrix(viewport.getCamera().combined);

        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        for (int[] step : path) {
            shapeRenderer.setColor(pathFill);
            shapeRenderer.rect(step[0] * tileSizeScale, step[1] * tileSizeScale, tileSizeScale, tileSizeScale);
        }
        shapeRenderer.setColor(targetConfirmFill);
        shapeRenderer.rect(targetX * tileSizeScale, targetY * tileSizeScale, tileSizeScale, tileSizeScale);
        shapeRenderer.end();

        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        for (int[] step : path) {
            shapeRenderer.setColor(pathOutline);
            shapeRenderer.rect(step[0] * tileSizeScale, step[1] * tileSizeScale, tileSizeScale, tileSizeScale);
        }
        shapeRenderer.setColor(targetConfirmOutline);
        shapeRenderer.rect(targetX * tileSizeScale, targetY * tileSizeScale, tileSizeScale, tileSizeScale);
        shapeRenderer.end();

        float pad = tileSizeScale * 0.2f;
        float x0 = targetX * tileSizeScale + pad;
        float y0 = targetY * tileSizeScale + pad;
        float x1 = (targetX + 1) * tileSizeScale - pad;
        float y1 = (targetY + 1) * tileSizeScale - pad;
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(targetConfirmOutline);
        shapeRenderer.line(x0, y0, x1, y1);
        shapeRenderer.line(x0, y1, x1, y0);
        shapeRenderer.end();

        drawPreviewAttackRange(selected, targetX, targetY, currentTeam, characters);
    }

    /** Vykreslí náhľad rozsahu útoku. */
    private void drawPreviewAttackRange(AbstractUnit attacker, int originX, int originY, Player currentTeam, List<AbstractUnit> characters) {
        int maxX = mapBorderX();
        int maxY = mapBorderY();
        int range = attacker.getAttackRange();
        int dz = Math.max(1, attacker.getDeadzone());

        shapeRenderer.setProjectionMatrix(viewport.getCamera().combined);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        for (int dx = -range; dx <= range; dx++) {
            for (int dy = -range; dy <= range; dy++) {
                int tx = originX + dx;
                int ty = originY + dy;
                if (tx < 0 || tx > maxX || ty < 0 || ty > maxY) continue;
                int dist = Math.abs(dx) + Math.abs(dy);
                if (dist < dz || dist > range) continue;
                boolean hasEnemy = getEnemyAt(tx, ty, currentTeam, characters) != null;
                shapeRenderer.setColor(hasEnemy ? previewTargetFill : previewAttackFill);
                shapeRenderer.rect(tx * tileSizeScale, ty * tileSizeScale, tileSizeScale, tileSizeScale);
            }
        }
        shapeRenderer.end();

        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        for (int dx = -range; dx <= range; dx++) {
            for (int dy = -range; dy <= range; dy++) {
                int tx = originX + dx;
                int ty = originY + dy;
                if (tx < 0 || tx > maxX || ty < 0 || ty > maxY) continue;
                int dist = Math.abs(dx) + Math.abs(dy);
                if (dist < dz || dist > range) continue;
                boolean hasEnemy = getEnemyAt(tx, ty, currentTeam, characters) != null;
                shapeRenderer.setColor(hasEnemy ? previewTargetOutline : previewAttackOutline);
                shapeRenderer.rect(tx * tileSizeScale, ty * tileSizeScale, tileSizeScale, tileSizeScale);
            }
        }
        shapeRenderer.end();
    }

    /** Nájde cestu medzi dvoma dlaždicami. */
    private List<int[]> findPath(int sx, int sy, int tx, int ty, AbstractUnit selected, List<AbstractUnit> characters) {
        int maxX = mapBorderX();
        int maxY = mapBorderY();
        if (sx == tx && sy == ty) return Collections.emptyList();

        Map<Long, Long> cameFrom = new HashMap<>();
        Map<Long, Integer> costSoFar = new HashMap<>();
        PriorityQueue<PositionCost> pq = new PriorityQueue<>(Comparator.comparingInt(a -> a.cost));

        long startKey = encode(sx, sy);
        long goalKey = encode(tx, ty);

        costSoFar.put(startKey, 0);
        pq.add(new PositionCost(sx, sy, 0));

        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

        while (!pq.isEmpty()) {
            PositionCost curr = pq.poll();
            long curKey = encode(curr.x, curr.y);

            if (curr.cost > costSoFar.getOrDefault(curKey, Integer.MAX_VALUE)) continue;
            if (curr.x == tx && curr.y == ty) break;

            for (int[] d : dirs) {
                int nx = curr.x + d[0];
                int ny = curr.y + d[1];
                if (nx < 0 || nx > maxX || ny < 0 || ny > maxY) continue;

                int tileCost = getMoveCost(nx, ny);
                if (tileCost >= 99) continue;
                if (isOccupied(nx, ny, selected, characters)) continue;

                long nk = encode(nx, ny);
                int newCost = curr.cost + tileCost;

                if (newCost < costSoFar.getOrDefault(nk, Integer.MAX_VALUE)) {
                    costSoFar.put(nk, newCost);
                    cameFrom.put(nk, curKey);
                    pq.add(new PositionCost(nx, ny, newCost));
                }
            }
        }

        if (!cameFrom.containsKey(goalKey)) return Collections.emptyList();

        List<int[]> path = new ArrayList<>();
        long cur = goalKey;
        while (cur != startKey) {
            path.add(decode(cur));
            cur = cameFrom.get(cur);
        }
        Collections.reverse(path);
        if (!path.isEmpty()) path.removeLast();
        return path;
    }

    /**
     * Je dlaždica dosiahnuteľná?
     */
    public boolean isReachable(AbstractUnit selected, int tx, int ty, List<AbstractUnit> characters) {
        int maxX = mapBorderX();
        int maxY = mapBorderY();
        if (tx < 0 || tx > maxX || ty < 0 || ty > maxY) return false;
        if (isOccupied(tx, ty, selected, characters)) return false;
        if (tx == selected.getTileX() && ty == selected.getTileY()) return true;

        int cost = getMinCostTo(selected.getTileX(), selected.getTileY(), tx, ty, selected, characters);
        return cost <= moveRange;
    }

    /** Vráti minimálnu cenu pohybu. */
    private int getMinCostTo(int sx, int sy, int tx, int ty, AbstractUnit selected, List<AbstractUnit> characters) {
        if (sx == tx && sy == ty) return 0;

        int maxX = mapBorderX();
        int maxY = mapBorderY();

        Map<Long, Integer> minCost = new HashMap<>();
        PriorityQueue<PositionCost> pq = new PriorityQueue<>(Comparator.comparingInt(a -> a.cost));

        long startKey = encode(sx, sy);
        minCost.put(startKey, 0);
        pq.add(new PositionCost(sx, sy, 0));

        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

        while (!pq.isEmpty()) {
            PositionCost curr = pq.poll();
            long curKey = encode(curr.x, curr.y);

            if (curr.cost > minCost.getOrDefault(curKey, Integer.MAX_VALUE)) continue;
            if (curr.x == tx && curr.y == ty) return curr.cost;

            for (int[] d : dirs) {
                int nx = curr.x + d[0];
                int ny = curr.y + d[1];
                if (nx < 0 || nx > maxX || ny < 0 || ny > maxY) continue;

                int tileCost = getMoveCost(nx, ny);
                if (tileCost >= 99) continue;
                if (isOccupied(nx, ny, selected, characters)) continue;

                long nk = encode(nx, ny);
                int newCost = curr.cost + tileCost;

                if (newCost < minCost.getOrDefault(nk, Integer.MAX_VALUE)) {
                    minCost.put(nk, newCost);
                    pq.add(new PositionCost(nx, ny, newCost));
                }
            }
        }
        return Integer.MAX_VALUE;
    }

    /** Vráti cenu pohybu na dlaždici. */
    private int getMoveCost(int tx, int ty) {
        int maxX = mapBorderX();
        int maxY = mapBorderY();
        if (tx < 0 || tx > maxX || ty < 0 || ty > maxY) return 99;
        return moveCosts[tx][ty];
    }

    /** Vykoná akciu pre každú dosiahnuteľnú dlaždicu. */
    private void forEachReachableTile(AbstractUnit current, int maxX, int maxY, List<AbstractUnit> characters, TileAction action) {
        Map<Long, Integer> minCost = new HashMap<>();
        PriorityQueue<PositionCost> pq = new PriorityQueue<>(Comparator.comparingInt(a -> a.cost));

        long startKey = encode(current.getTileX(), current.getTileY());
        minCost.put(startKey, 0);
        pq.add(new PositionCost(current.getTileX(), current.getTileY(), 0));

        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

        while (!pq.isEmpty()) {
            PositionCost curr = pq.poll();
            long curKey = encode(curr.x, curr.y);

            if (curr.cost > minCost.getOrDefault(curKey, Integer.MAX_VALUE)) continue;
            if (curr.cost > 0) action.apply(curr.x, curr.y);

            for (int[] d : dirs) {
                int nx = curr.x + d[0];
                int ny = curr.y + d[1];
                if (nx < 0 || nx > maxX || ny < 0 || ny > maxY) continue;

                int tileCost = getMoveCost(nx, ny);
                if (tileCost >= 99) continue;
                if (isOccupied(nx, ny, current, characters)) continue;

                int newC = curr.cost + tileCost;
                if (newC <= moveRange && newC < minCost.getOrDefault(encode(nx, ny), Integer.MAX_VALUE)) {
                    minCost.put(encode(nx, ny), newC);
                    pq.add(new PositionCost(nx, ny, newC));
                }
            }
        }
    }

    /** Zakóduje súradnice. */
    private static long encode(int x, int y) {
        return ((long) x << 16) | (y & 0xFFFFL);
    }

    /** Dekóduje súradnice. */
    private static int[] decode(long k) {
        return new int[]{(int) (k >> 16), (int) (k & 0xFFFFL)};
    }

    /**
     * Vykreslí rozsah útoku.
     */
    public void drawAttackRange(AbstractUnit attacker, Player currentTeam, List<AbstractUnit> characters) {
        int maxX = mapBorderX();
        int maxY = mapBorderY();
        shapeRenderer.setProjectionMatrix(viewport.getCamera().combined);

        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        forEachAttackableTile(attacker, maxX, maxY, (tx, ty) -> {
            boolean hasEnemy = getEnemyAt(tx, ty, currentTeam, characters) != null;
            shapeRenderer.setColor(hasEnemy ? targetFill : attackFill);
            shapeRenderer.rect(tx * tileSizeScale, ty * tileSizeScale, tileSizeScale, tileSizeScale);
        });
        shapeRenderer.end();

        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        forEachAttackableTile(attacker, maxX, maxY, (tx, ty) -> {
            boolean hasEnemy = getEnemyAt(tx, ty, currentTeam, characters) != null;
            shapeRenderer.setColor(hasEnemy ? targetOutline : attackOutline);
            shapeRenderer.rect(tx * tileSizeScale, ty * tileSizeScale, tileSizeScale, tileSizeScale);
        });
        shapeRenderer.setColor(selectedOutline);
        shapeRenderer.rect(attacker.getTileX() * tileSizeScale, attacker.getTileY() * tileSizeScale, tileSizeScale, tileSizeScale);
        shapeRenderer.end();
    }

    /** Vykoná akciu pre každú dlaždicu v dosahu útoku. */
    private void forEachAttackableTile(AbstractUnit attacker, int maxX, int maxY, TileAction action) {
        int range = attacker.getAttackRange();
        for (int dx = -range; dx <= range; dx++) {
            for (int dy = -range; dy <= range; dy++) {
                int tx = attacker.getTileX() + dx;
                int ty = attacker.getTileY() + dy;
                if (tx < 0 || tx > maxX || ty < 0 || ty > maxY) continue;
                if (!attacker.canAttackTile(tx, ty)) continue;
                action.apply(tx, ty);
            }
        }
    }

    /** Je dlaždica obsadená? */
    private boolean isOccupied(int tx, int ty, AbstractUnit current, List<AbstractUnit> characters) {
        for (AbstractUnit c : characters) {
            if (c != current && c.getTileX() == tx && c.getTileY() == ty) return true;
        }
        return false;
    }

    /** Vráti nepriateľa na dlaždici. */
    private AbstractUnit getEnemyAt(int tx, int ty, Player currentTeam, List<AbstractUnit> characters) {
        for (AbstractUnit c : characters) {
            if (currentTeam.ownsUnit(c)) continue;
            if (c.getTileX() == tx && c.getTileY() == ty) return c;
        }
        return null;
    }

    /** Vráti hranicu mapy X. */
    private int mapBorderX() {
        return (int) (viewport.getWorldWidth() / tileSizeScale) - 1;
    }

    /** Vráti hranicu mapy Y. */
    private int mapBorderY() {
        return (int) (GameScreen.mapHeight / tileSizeScale) - 1;
    }

    /** Vytvorí farbu s alfa kanálom. */
    private static Color withAlpha(Color base, float alpha) {
        return new Color(base.r, base.g, base.b, alpha);
    }

    /**
     * Akcia na dlaždici.
     */
    @FunctionalInterface
    interface TileAction {
        void apply(int tx, int ty);
    }

    /** Pozícia s cenou. */
    private static class PositionCost {

        final int x, y, cost;

        PositionCost(int x, int y, int cost) {
            this.x = x;
            this.y = y;
            this.cost = cost;
        }
    }
}
