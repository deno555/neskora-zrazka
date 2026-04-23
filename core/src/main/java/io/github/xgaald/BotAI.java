package io.github.xgaald;

import io.github.xgaald.ai.AIStrategy;
import io.github.xgaald.units.HumanMelee;
import io.github.xgaald.units.HumanRange;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Logger;

/**
 * AI založená na pravidlách. Implementuje {@link AIStrategy}.
 */
public class BotAI implements AIStrategy {

    /** Logger pre AI. */
    private static final Logger AiLog = Logger.getLogger(BotAI.class.getName());

    /** Všetci hráči v hre. */
    private final Player[] players;

    /** Všetky jednotky na mape. */
    private final List<AbstractUnit> allUnits;

    /** Správca budov. */
    private final BuildingManager buildingManager;

    /** Správca ťahov. */
    private final TurnManager turnManager;

    /** Spracovateľ boja. */
    private final CombatHandler combat;

    /** Spracovateľ produkcie. */
    private final ProductionHandler production;

    /** Mierka veľkosti dlaždice. */
    private final float tileSizeScale;

    /** Hranica mapy X. */
    private final int mapBorderX;

    /** Hranica mapy Y. */
    private final int mapBorderY;

    /** Rozsah pohybu. */
    private final int moveRange;

    /** Ceny pohybu pre každú dlaždicu. */
    private final int[][] moveCosts;

    /**
     * Instantiates a new Bot ai.
     *
     * @param players the players
     * @param allUnits the all units
     * @param buildingManager the building manager
     * @param turnManager the turn manager
     * @param combat the combat
     * @param production the production
     * @param tileSizeScale the tile size scale
     * @param mapBorderX the map border x
     * @param mapBorderY the map border y
     * @param moveRange the move range
     * @param moveCosts the move costs
     */
    public BotAI(Player[] players, List<AbstractUnit> allUnits, BuildingManager buildingManager, TurnManager turnManager, CombatHandler combat, ProductionHandler production, float tileSizeScale, int mapBorderX, int mapBorderY, int moveRange, int[][] moveCosts) {
        this.players = players;
        this.allUnits = allUnits;
        this.buildingManager = buildingManager;
        this.turnManager = turnManager;
        this.combat = combat;
        this.production = production;
        this.tileSizeScale = tileSizeScale;
        this.mapBorderX = mapBorderX;
        this.mapBorderY = mapBorderY;
        this.moveRange = moveRange;
        this.moveCosts = moveCosts;
    }

    /** Vykoná ťah bota. */
    @Override
    public String executeTurn(int botPlayerIndex) {
        Player bot = players[botPlayerIndex];
        StringBuilder log = new StringBuilder();

        // 1. Produkcia: preferovať lukostrelca, inak bojovníka
        for (Building b : buildingManager.getBuildings()) {
            if (b.getType() != Building.Type.FACTORY) continue;
            if (b.getOwnerIndex() != bot.getTeamIndex()) continue;

            ProductionHandler.ProductionResult result = production.produceSafe(bot, b, ProductionHandler.UnitType.RANGED, allUnits);
            if (!result.success) {
                result = production.produceSafe(bot, b, ProductionHandler.UnitType.MELEE, allUnits);
            }
            if (result.success) {
                log.append(teamName(botPlayerIndex)).append(" produced a unit. ");
            }
        }

        // 2. Akcia pre každú pohyblivú jednotku
        new ArrayList<>(bot.getUnits()).stream().filter(u -> !u.isImmovable())
            .filter(u -> !turnManager.hasMoved(u)).forEach(u -> {
                String action = actWithUnit(u, bot, botPlayerIndex);
                if (action != null) log.append(action).append(" ");
            });

        // 3. Poistka: označiť každú nepohnutú jednotku
        bot.getUnits().stream().filter(u -> !u.isImmovable()).filter(u -> !turnManager.hasMoved(u))
            .forEach(turnManager::markMoved);

        // 4. Ukončiť ťah
        AbstractUnit anyUnit = bot.getUnits().stream().filter(u -> !u.isImmovable())
            .findFirst().orElse(null);
        turnManager.finishCharacterTurn(anyUnit);

        AiLog.info("Bot " + botPlayerIndex + " turn: " + log);
        return log.toString().trim();
    }

    /** Rozhodnutie pre jednotku. */
    private String actWithUnit(AbstractUnit unit, Player bot, int botIdx) {
        AbstractUnit target = bestAttackTarget(unit, botIdx);
        if (target != null) return doAttack(unit, target, botIdx);

        int[] dest = chooseMoveDestination(unit, bot, botIdx);
        if (dest != null && (dest[0] != unit.getTileX() || dest[1] != unit.getTileY())) {
            unit.snapToTile(dest[0], dest[1], mapBorderX, mapBorderY, tileSizeScale);
        }
        turnManager.markMoved(unit);

        target = bestAttackTarget(unit, botIdx);
        if (target != null) return doAttack(unit, target, botIdx);

        return teamName(botIdx) + " moved";
    }

    /** Nájde najlepší cieľ útoku. */
    private AbstractUnit bestAttackTarget(AbstractUnit unit, int botIdx) {
        Player bot = players[botIdx];
        return allUnits.stream().filter(c -> !bot.ownsUnit(c))
            .filter(c -> unit.canAttackTile(c.getTileX(), c.getTileY()))
            .max((a, b2) -> Integer.compare(scoreTarget(unit, a), scoreTarget(unit, b2)))
            .orElse(null);
    }

    /** Ohodnotí cieľ útoku. */
    private int scoreTarget(AbstractUnit attacker, AbstractUnit target) {
        Building shelter = buildingManager.getBuildingAt(target.getTileX(), target.getTileY());
        int eff = shelter != null ? shelter.getType().applyReduction(attacker.getDamage()) : attacker.getDamage();
        int score = 0;
        if (eff >= target.getCurrentHp()) score += 1000;
        score -= target.getCurrentHp();
        if (target.isImmovable()) score += 500;
        return score;
    }

    /** Vykoná útok. */
    private String doAttack(AbstractUnit attacker, AbstractUnit target, int botIdx) {
        CombatHandler.AttackResult result = combat.attackUnit(attacker, target);
        turnManager.markMoved(attacker);

        if (result.statueDestroyed) return teamName(botIdx) + " destroyed a statue!";
        if (result.killed) return teamName(botIdx) + " killed a unit!";
        return teamName(botIdx) + " hit for " + result.effectiveDamage;
    }

    /** Vyberie cieľ pohybu. */
    private int[] chooseMoveDestination(AbstractUnit unit, Player bot, int botIdx) {
        List<int[]> reachable = computeReachableTiles(unit);

        int[] attackPos = bestAttackPosition(unit, reachable, botIdx);
        if (attackPos != null) return attackPos;

        int[] captureTile = bestCaptureTile(unit, reachable, bot);
        if (captureTile != null) return captureTile;

        int[] approachBuilding = approachTarget(unit, reachable, buildingGoals(bot));
        if (approachBuilding != null) return approachBuilding;

        return approachTarget(unit, reachable, enemyGoals(botIdx));
    }

    /** Vypočíta dosiahnuteľné dlaždice. */
    private List<int[]> computeReachableTiles(AbstractUnit unit) {
        List<int[]> result = new ArrayList<>();
        result.add(new int[]{unit.getTileX(), unit.getTileY()});

        java.util.Map<Long, Integer> minCost = new java.util.HashMap<>();
        java.util.PriorityQueue<int[]> pq = new java.util.PriorityQueue<>((a, b) -> Integer.compare(a[2], b[2]));

        long startKey = encode(unit.getTileX(), unit.getTileY());
        minCost.put(startKey, 0);
        pq.add(new int[]{unit.getTileX(), unit.getTileY(), 0});

        int[][] dirs = {{1,0},{-1,0},{0,1},{0,-1}};
        while (!pq.isEmpty()) {
            int[] curr = pq.poll();
            long curKey = encode(curr[0], curr[1]);
            if (curr[2] > minCost.getOrDefault(curKey, Integer.MAX_VALUE)) continue;

            for (int[] d : dirs) {
                int nx = curr[0] + d[0], ny = curr[1] + d[1];
                if (nx < 0 || nx > mapBorderX || ny < 0 || ny > mapBorderY) continue;
                int tc = getMoveCost(nx, ny);
                if (tc >= 99) continue;
                if (isOccupiedByOther(nx, ny, unit)) continue;
                int nc = curr[2] + tc;
                long nk = encode(nx, ny);
                if (nc <= moveRange && nc < minCost.getOrDefault(nk, Integer.MAX_VALUE)) {
                    minCost.put(nk, nc);
                    result.add(new int[]{nx, ny});
                    pq.add(new int[]{nx, ny, nc});
                }
            }
        }
        return result;
    }

    /** Nájde najlepšiu pozíciu pre útok. */
    private int[] bestAttackPosition(AbstractUnit unit, List<int[]> reachable, int botIdx) {
        int[] bestTile = null;
        int bestScore = Integer.MIN_VALUE;

        for (int[] tile : reachable) {
            int origX = unit.getTileX(), origY = unit.getTileY();
            simulatePosition(unit, tile[0], tile[1]);
            AbstractUnit target = bestAttackTarget(unit, botIdx);
            simulatePosition(unit, origX, origY);

            if (target == null) continue;
            int score = scoreTarget(unit, target);
            if (score > bestScore) { bestScore = score; bestTile = tile; }
        }
        return bestTile;
    }

    /**
     * Dočasne presunie jednotku na simuláciu.
     * Pozícia spritu sa obnoví, aby sa zachovala vizuálna pozícia.
     */
    private void simulatePosition(AbstractUnit unit, int tx, int ty) {
        float savedX = unit.getSprite().getX();
        float savedY = unit.getSprite().getY();
        unit.snapToTile(tx, ty, mapBorderX, mapBorderY, tileSizeScale);
        unit.getSprite().setPosition(savedX, savedY);
    }

    /** Nájde najlepšiu dlaždicu na zajatie budovy. */
    private int[] bestCaptureTile(AbstractUnit unit, List<int[]> reachable, Player bot) {
        return reachable.stream()
            .filter(tile -> {
                Building b = buildingManager.getBuildingAt(tile[0], tile[1]);
                return b != null && b.getOwnerIndex() != bot.getTeamIndex();
            })
            .min(Comparator.comparingInt(a -> manhattan(a[0], a[1], unit.getTileX(), unit.getTileY())))
            .orElse(null);
    }

    /** Priblíži sa k cieľu. */
    private int[] approachTarget(AbstractUnit unit, List<int[]> reachable, List<int[]> goals) {
        if (goals.isEmpty()) return null;
        int[] bestTile = null;
        int bestDist = Integer.MAX_VALUE;
        for (int[] tile : reachable) {
            for (int[] goal : goals) {
                int d = manhattan(tile[0], tile[1], goal[0], goal[1]);
                if (d < bestDist) { bestDist = d; bestTile = tile; }
            }
        }
        return bestTile;
    }

    /** Získa ciele budov. */
    private List<int[]> buildingGoals(Player bot) {
        List<int[]> goals = new ArrayList<>();
        buildingManager.getBuildings().stream().filter(b -> b.getOwnerIndex() != bot.getTeamIndex())
            .forEach(b -> goals.add(new int[]{b.getTileX(), b.getTileY()}));
        return goals;
    }

    /** Získa ciele nepriateľov. */
    private List<int[]> enemyGoals(int botIdx) {
        Player bot = players[botIdx];
        List<int[]> goals = new ArrayList<>();
        allUnits.stream().filter(u -> !bot.ownsUnit(u))
            .forEach(u -> goals.add(new int[]{u.getTileX(), u.getTileY()}));
        return goals;
    }

    /** Vráti cenu pohybu na dlaždici. */
    private int getMoveCost(int tx, int ty) {
        if (tx < 0 || tx >= moveCosts.length) return 99;
        if (ty < 0 || ty >= moveCosts[0].length) return 99;
        return moveCosts[tx][ty];
    }

    /** Zistí, či je dlaždica obsadená inou jednotkou. */
    private boolean isOccupiedByOther(int tx, int ty, AbstractUnit self) {
        return allUnits.stream().anyMatch(u -> u != self && u.getTileX() == tx && u.getTileY() == ty);
    }

    /** Manhattan vzdialenosť. */
    private static int manhattan(int x1, int y1, int x2, int y2) {
        return Math.abs(x1 - x2) + Math.abs(y1 - y2);
    }

    /** Zakóduje súradnice do long. */
    private static long encode(int x, int y) {
        return ((long) x << 16) | (y & 0xFFFFL);
    }

    /** Názvy tímov. */
    private static final String[] teamNames = {"Blue", "Red", "Green", "Yellow"};

    /** Vráti názov tímu podľa indexu. */
    private static String teamName(int idx) {
        return idx < teamNames.length ? teamNames[idx] : "Bot " + (idx + 1);
    }
}
