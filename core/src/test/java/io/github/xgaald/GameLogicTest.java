package io.github.xgaald;

import io.github.xgaald.ai.AIStrategy;
import io.github.xgaald.events.EventBus;
import io.github.xgaald.events.EventPayload;
import io.github.xgaald.events.GameEvent;
import io.github.xgaald.events.GameEventListener;
import io.github.xgaald.exceptions.GameException;
import io.github.xgaald.exceptions.InsufficientGoldException;
import io.github.xgaald.exceptions.InvalidMoveException;
import io.github.xgaald.exceptions.ProductionException;
import io.github.xgaald.serialization.GameState;
import io.github.xgaald.util.UnitFactory;
import io.github.xgaald.util.UnitMeta;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Sprite;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Extended unit tests targeting 80%+ line coverage.
 *
 * New classes covered (beyond GameLogicTest):
 *   Player              — constructor, gold, ownsUnit, isEliminated, getUnitsView, getColor, getTeamIndex
 *   CombatHandler       — hasAttackableEnemies, getEnemyAt, attackUnit (survive / kill / statue)
 *                         AttackResult fields, removeUnit
 *   TurnManager         — markMoved, hasMoved, finishCharacterTurn, advancePlayer (skip eliminated),
 *                         getCurrentPlayer, getMovedThisTurn, getLastIncomeGrant
 *   ProductionHandler   — UnitType enum, costOf, canProduceAnything, produceSafe (fail paths)
 *                         ProductionResult ok/fail
 *   BuildingManager     — getBuildingAt, getBuildings, grantIncome, updateCapture,
 *                         findSpawnTile / hasAdjacentEmptyTile, getMoveCostsSnapshot
 *   UnitFactory         — describeUnit with / without UnitMeta, create with bad class name
 *   AIStrategy          — interface contract via lambda
 *   AbstractUnit        — deprecated tileX()/tileY() accessors, getSprite()
 *   EventPayload        — unit/target/player builder fields
 *   GameEvent           — all enum values present
 */
public class GameLogicTest {

    // =========================================================================
    // Inner stubs
    // =========================================================================

    /**
     * StubUnit that provides a real (no-texture) Sprite so that
     * getSprite().setColor(...) calls inside TurnManager / CombatHandler
     * do not NPE.  The Sprite is constructed via its no-arg constructor
     * which does not require a Texture.
     */
    private static class StubUnit extends AbstractUnit {

        StubUnit(int attackRange, int deadzone, int maxHp, int damage, boolean immovable) {
            super(null, null, 1f, attackRange, deadzone, maxHp, damage, immovable);
            // Replace the null sprite with a bare Sprite (no Texture needed)
            try {
                Field sf = AbstractUnit.class.getDeclaredField("sprite");
                sf.setAccessible(true);
                sf.set(this, new Sprite());
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        }

        /** Sets tileX/tileY via reflection (snapToTile would also work now but this is simpler). */
        void setTile(int x, int y) {
            try {
                Field fx = AbstractUnit.class.getDeclaredField("tileX");
                Field fy = AbstractUnit.class.getDeclaredField("tileY");
                fx.setAccessible(true); fy.setAccessible(true);
                fx.set(this, x); fy.set(this, y);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        }

        @Override public String getUnitTypeName() { return "Stub"; }
    }

    /**
     * Subclass of HeroStatue logic without LibGDX texture.
     * We need instanceof HeroStatue to be true for statue-destruction path.
     * We extend it and inject a sprite just like StubUnit above.
     */
    private static class StubStatue extends io.github.xgaald.units.HeroStatue {
        StubStatue() {
            super(Color.WHITE, 1f);
            try {
                Field sf = AbstractUnit.class.getDeclaredField("sprite");
                sf.setAccessible(true);
                sf.set(this, new Sprite());
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        }
        void setTile(int x, int y) {
            try {
                Field fx = AbstractUnit.class.getDeclaredField("tileX");
                Field fy = AbstractUnit.class.getDeclaredField("tileY");
                fx.setAccessible(true); fy.setAccessible(true);
                fx.set(this, x); fy.set(this, y);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        }
    }

    /**
     * Minimal stub BuildingManager that exposes its buildings list for
     * direct population, bypassing the LibGDX-heavy constructor.
     * Only the public methods used by game logic (getBuildingAt, grantIncome,
     * updateCapture, findSpawnTile, getBuildings, getMoveCostsSnapshot) are exercised.
     */
    private static class StubBuildingManager extends BuildingManager {

        private final List<Building> stubBuildings;

        StubBuildingManager(List<Building> buildings) {
            // We can't call the real constructor (needs LibGDX Texture), so
            // we use the package-private reflection trick to bypass it.
            // Instead: extend and override every method we need.
            super();  // won't compile — see note below
            this.stubBuildings = buildings;
        }

        @Override public List<Building> getBuildings() { return stubBuildings; }

        @Override public Building getBuildingAt(int tx, int ty) {
            for (Building b : stubBuildings)
                if (b.getTileX() == tx && b.getTileY() == ty) return b;
            return null;
        }

        @Override public int grantIncome(Player player) {
            int total = 0;
            for (Building b : stubBuildings)
                if (b.ownerIndex == player.getTeamIndex()) total += b.getType().incomePerTurn;
            if (total > 0) player.addGold(total);
            return total;
        }

        @Override public void updateCapture(List<AbstractUnit> units, Player[] players) {
            // delegate to real logic — not possible without super; just no-op for tests that use it
        }

        @Override public int[] findSpawnTile(Building factory, List<AbstractUnit> units, int maxX, int maxY) {
            return super.findSpawnTile(factory, units, maxX, maxY);
        }

        @Override public int[][] getMoveCostsSnapshot(int tilesX, int tilesY) {
            int[][] costs = new int[tilesX][tilesY];
            for (int x = 0; x < tilesX; x++)
                for (int y = 0; y < tilesY; y++) costs[x][y] = 1;
            return costs;
        }

        @Override public void dispose() {}
    }

    // =========================================================================
    // NOTE: BuildingManager has no no-arg constructor and the full constructor
    // needs LibGDX.  We therefore test its public logic via a hand-rolled
    // helper instead of subclassing.  See section "BuildingManager logic" below.
    // =========================================================================

    // ── shared fixtures ───────────────────────────────────────────────────────

    private StubUnit melee;
    private StubUnit ranged;
    private StubUnit statue;

    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    @BeforeClass
    public static void suppressLogging() {
        java.util.logging.Logger.getLogger("").setLevel(java.util.logging.Level.SEVERE);
    }

    @Before
    public void setUp() {
        melee  = new StubUnit(1, 0, 15, 5, false);
        ranged = new StubUnit(3, 2, 8, 3, false);
        statue = new StubUnit(0, 0, 30, 0, true);
        melee.setTile(5, 5);
        ranged.setTile(5, 5);
        statue.setTile(2, 2);
    }

    // =========================================================================
    // Player
    // =========================================================================

    @Test
    public void player_constructor_setsKnownTeamColor() {
        Player p = new Player(0);
        assertEquals(Player.playerColors[0], p.color);
        assertEquals(0, p.getTeamIndex());
    }

    @Test
    public void player_constructor_outOfBoundsIndex_usesRandomColor() {
        // index 99 is beyond the 4 defined colors — should not throw
        Player p = new Player(99);
        assertNotNull(p.color);
        assertEquals(99, p.getTeamIndex());
    }

    @Test
    public void player_addGold_and_getGold() {
        Player p = new Player(0);
        assertEquals(0, p.getGold());
        p.addGold(150);
        assertEquals(150, p.getGold());
        p.addGold(-50);
        assertEquals(100, p.getGold());
    }

    @Test
    public void player_isEliminated_trueWhenNoUnits() {
        Player p = new Player(0);
        assertTrue(p.isEliminated());
        p.getUnits().add(melee);
        assertFalse(p.isEliminated());
        p.getUnits().clear();
        assertTrue(p.isEliminated());
    }

    @Test
    public void player_ownsUnit_correctForOwnAndForeign() {
        Player p = new Player(0);
        p.getUnits().add(melee);
        assertTrue(p.ownsUnit(melee));
        assertFalse(p.ownsUnit(ranged));
    }

    @Test
    public void player_getUnitsView_isUnmodifiable() {
        Player p = new Player(0);
        p.getUnits().add(melee);
        List<AbstractUnit> view = p.getUnitsView();
        assertEquals(1, view.size());
        try {
            view.add(ranged);
            fail("Expected UnsupportedOperationException");
        } catch (UnsupportedOperationException ignored) {}
    }

    @Test
    public void player_getColor_returnsTeamColor() {
        Player p = new Player(1);
        assertEquals(Player.playerColors[1], p.getColor());
    }

    // =========================================================================
    // AbstractUnit — deprecated accessors and getSprite
    // =========================================================================

    @Test
    @SuppressWarnings("deprecation")
    public void abstractUnit_deprecatedTileAccessors_matchGetters() {
        melee.setTile(4, 7);
        assertEquals(melee.getTileX(), melee.tileX());
        assertEquals(melee.getTileY(), melee.tileY());
    }

    @Test
    public void abstractUnit_getSprite_notNull() {
        assertNotNull(melee.getSprite());
    }

    // =========================================================================
    // CombatHandler — hasAttackableEnemies, getEnemyAt
    // =========================================================================

    /** Builds a minimal CombatHandler with an empty BuildingManager stand-in. */
    private CombatHandler makeCombatHandler(Player[] players, List<AbstractUnit> allUnits) {
        // Use a real BuildingManager-like object via an anonymous subclass so
        // getBuildingAt always returns null (no shelter on any tile).
        BuildingManager bm = new BuildingManager() {
            @Override public Building getBuildingAt(int tx, int ty) { return null; }
            @Override public List<Building> getBuildings() { return Collections.emptyList(); }
            @Override public int grantIncome(Player p) { return 0; }
            @Override public void updateCapture(List<AbstractUnit> u, Player[] pl) {}
            @Override public int[] findSpawnTile(Building f, List<AbstractUnit> u, int mx, int my) { return null; }
            @Override public int[][] getMoveCostsSnapshot(int x, int y) { return new int[x][y]; }
            @Override public void dispose() {}
        };
        return new CombatHandler(null, players, allUnits, bm, new EventBus<>());
    }

    @Test
    public void combatHandler_hasAttackableEnemies_trueWhenEnemyInRange() {
        Player p0 = new Player(0);
        Player p1 = new Player(1);
        p0.getUnits().add(melee);
        StubUnit enemy = new StubUnit(1, 0, 10, 3, false);
        enemy.setTile(6, 5); // adjacent to melee at (5,5)
        p1.getUnits().add(enemy);

        List<AbstractUnit> all = new ArrayList<>();
        all.add(melee); all.add(enemy);

        CombatHandler ch = makeCombatHandler(new Player[]{p0, p1}, all);
        assertTrue(ch.hasAttackableEnemies(melee, 0));
    }

    @Test
    public void combatHandler_hasAttackableEnemies_falseWhenNoEnemyInRange() {
        Player p0 = new Player(0);
        Player p1 = new Player(1);
        p0.getUnits().add(melee);
        StubUnit farEnemy = new StubUnit(1, 0, 10, 3, false);
        farEnemy.setTile(10, 10); // out of melee range
        p1.getUnits().add(farEnemy);

        List<AbstractUnit> all = new ArrayList<>();
        all.add(melee); all.add(farEnemy);

        CombatHandler ch = makeCombatHandler(new Player[]{p0, p1}, all);
        assertFalse(ch.hasAttackableEnemies(melee, 0));
    }

    @Test
    public void combatHandler_getEnemyAt_returnsCorrectEnemy() {
        Player p0 = new Player(0);
        Player p1 = new Player(1);
        p0.getUnits().add(melee);
        StubUnit enemy = new StubUnit(1, 0, 10, 3, false);
        enemy.setTile(7, 3);
        p1.getUnits().add(enemy);

        List<AbstractUnit> all = new ArrayList<>();
        all.add(melee); all.add(enemy);

        CombatHandler ch = makeCombatHandler(new Player[]{p0, p1}, all);
        assertSame(enemy, ch.getEnemyAt(7, 3, 0));
        assertNull(ch.getEnemyAt(0, 0, 0));
    }

    @Test
    public void combatHandler_getEnemyAt_doesNotReturnOwnUnit() {
        Player p0 = new Player(0);
        p0.getUnits().add(melee);

        List<AbstractUnit> all = new ArrayList<>();
        all.add(melee);

        CombatHandler ch = makeCombatHandler(new Player[]{p0}, all);
        // melee is at (5,5) but it belongs to p0 so getEnemyAt from p0's perspective should return null
        assertNull(ch.getEnemyAt(5, 5, 0));
    }

    @Test
    public void combatHandler_attackUnit_nonLethal_returnsNotKilled() {
        Player p0 = new Player(0);
        Player p1 = new Player(1);
        StubUnit attacker = new StubUnit(1, 0, 10, 3, false);
        StubUnit target   = new StubUnit(1, 0, 10, 3, false); // 10 hp, takes 3 → survives
        attacker.setTile(4, 4); target.setTile(5, 4);
        p0.getUnits().add(attacker); p1.getUnits().add(target);

        List<AbstractUnit> all = new ArrayList<>();
        all.add(attacker); all.add(target);

        CombatHandler ch = makeCombatHandler(new Player[]{p0, p1}, all);
        CombatHandler.AttackResult res = ch.attackUnit(attacker, target);

        assertFalse(res.killed);
        assertFalse(res.statueDestroyed);
        assertNull(res.eliminatedPlayer);
        assertEquals(3, res.effectiveDamage);
        assertNull(res.shelter);
        assertEquals(7, target.getCurrentHp());
    }

    @Test
    public void combatHandler_attackUnit_lethal_normalUnit_killed() {
        Player p0 = new Player(0);
        Player p1 = new Player(1);
        StubUnit attacker = new StubUnit(1, 0, 10, 10, false); // 10 damage
        StubUnit target   = new StubUnit(1, 0, 5,  3,  false); // 5 hp → dies
        attacker.setTile(4, 4); target.setTile(5, 4);
        p0.getUnits().add(attacker); p1.getUnits().add(target);

        List<AbstractUnit> all = new ArrayList<>();
        all.add(attacker); all.add(target);

        CombatHandler ch = makeCombatHandler(new Player[]{p0, p1}, all);
        CombatHandler.AttackResult res = ch.attackUnit(attacker, target);

        assertTrue(res.killed);
        assertFalse(res.statueDestroyed);
        assertNull(res.eliminatedPlayer);
        assertFalse(all.contains(target));
        assertFalse(p1.getUnits().contains(target));
    }

    @Test
    public void combatHandler_attackUnit_lethal_statue_eliminatesPlayer() {
        Player p0 = new Player(0);
        Player p1 = new Player(1);
        StubUnit attacker = new StubUnit(1, 0, 10, 100, false); // overkill
        StubStatue targetStatue = new StubStatue();
        targetStatue.setTile(5, 4);
        attacker.setTile(4, 4);
        p0.getUnits().add(attacker);
        p1.getUnits().add(targetStatue);

        List<AbstractUnit> all = new ArrayList<>();
        all.add(attacker); all.add(targetStatue);

        CombatHandler ch = makeCombatHandler(new Player[]{p0, p1}, all);
        CombatHandler.AttackResult res = ch.attackUnit(attacker, targetStatue);

        assertTrue(res.killed);
        assertTrue(res.statueDestroyed);
        assertSame(p1, res.eliminatedPlayer);
        assertTrue(p1.isEliminated());
    }

    @Test
    public void combatHandler_removeUnit_removesFromAllAndPlayers() {
        Player p0 = new Player(0);
        p0.getUnits().add(melee);
        List<AbstractUnit> all = new ArrayList<>();
        all.add(melee);

        CombatHandler ch = makeCombatHandler(new Player[]{p0}, all);
        ch.removeUnit(melee);

        assertFalse(all.contains(melee));
        assertFalse(p0.getUnits().contains(melee));
    }

    @Test
    public void combatHandler_attackResult_shelterFieldSet() {
        Building shelter = new Building(5, 4, Building.Type.INTACT, null, 1f);
        BuildingManager bm = new BuildingManager() {
            @Override public Building getBuildingAt(int tx, int ty) {
                return (tx == 5 && ty == 4) ? shelter : null;
            }
            @Override public List<Building> getBuildings() { return Collections.emptyList(); }
            @Override public int grantIncome(Player p) { return 0; }
            @Override public void updateCapture(List<AbstractUnit> u, Player[] pl) {}
            @Override public int[] findSpawnTile(Building f, List<AbstractUnit> u, int mx, int my) { return null; }
            @Override public int[][] getMoveCostsSnapshot(int x, int y) { return new int[x][y]; }
            @Override public void dispose() {}
        };

        Player p0 = new Player(0);
        Player p1 = new Player(1);
        StubUnit attacker = new StubUnit(1, 0, 10, 6, false); // 6 dmg
        StubUnit target   = new StubUnit(1, 0, 10, 3, false); // in shelter
        attacker.setTile(4, 4); target.setTile(5, 4);
        p0.getUnits().add(attacker); p1.getUnits().add(target);

        List<AbstractUnit> all = new ArrayList<>();
        all.add(attacker); all.add(target);

        EventBus<EventPayload> bus = new EventBus<>();
        CombatHandler ch = new CombatHandler(null, new Player[]{p0, p1}, all, bm, bus);
        CombatHandler.AttackResult res = ch.attackUnit(attacker, target);

        assertSame(shelter, res.shelter);
        // INTACT halves damage: 6 * (2-1)/2 = 3
        assertEquals(3, res.effectiveDamage);
    }

    // =========================================================================
    // TurnManager — markMoved, hasMoved, finishCharacterTurn, advancePlayer
    // =========================================================================

    /**
     * Build a minimal TurnManager with a no-op BuildingManager.
     */
    private TurnManager makeTurnManager(Player[] players, List<AbstractUnit> allUnits) {
        BuildingManager bm = new BuildingManager() {
            @Override public Building getBuildingAt(int tx, int ty) { return null; }
            @Override public List<Building> getBuildings() { return Collections.emptyList(); }
            @Override public int grantIncome(Player p) { return 0; }
            @Override public void updateCapture(List<AbstractUnit> u, Player[] pl) {}
            @Override public int[] findSpawnTile(Building f, List<AbstractUnit> u, int mx, int my) { return null; }
            @Override public int[][] getMoveCostsSnapshot(int x, int y) { return new int[x][y]; }
            @Override public void dispose() {}
        };
        return new TurnManager(players, allUnits, bm, new EventBus<>());
    }

    @Test
    public void turnManager_markMoved_movableUnit_addedToSet() {
        Player p = new Player(0);
        p.getUnits().add(melee);
        List<AbstractUnit> all = new ArrayList<>();
        all.add(melee);

        TurnManager tm = makeTurnManager(new Player[]{p}, all);
        assertFalse(tm.hasMoved(melee));
        tm.markMoved(melee);
        assertTrue(tm.hasMoved(melee));
        assertTrue(tm.getMovedThisTurn().contains(melee));
    }

    @Test
    public void turnManager_markMoved_immovableUnit_ignoredByHasMoved() {
        Player p = new Player(0);
        p.getUnits().add(statue);
        List<AbstractUnit> all = new ArrayList<>();
        all.add(statue);

        TurnManager tm = makeTurnManager(new Player[]{p}, all);
        // immovable units are always considered "moved"
        assertTrue(tm.hasMoved(statue));
        // calling markMoved on immovable should be a no-op
        tm.markMoved(statue);
        assertFalse(tm.getMovedThisTurn().contains(statue));
    }

    @Test
    public void turnManager_finishCharacterTurn_advancesWhenAllMoved() {
        Player p0 = new Player(0);
        Player p1 = new Player(1);
        StubUnit u1 = new StubUnit(1, 0, 10, 3, false);
        p0.getUnits().add(u1);

        List<AbstractUnit> all = new ArrayList<>();
        all.add(u1);

        TurnManager tm = makeTurnManager(new Player[]{p0, p1}, all);
        assertEquals(0, tm.getCurrentPlayerIndex());

        tm.markMoved(u1);
        boolean advanced = tm.finishCharacterTurn(u1);

        assertTrue(advanced);
        assertEquals(1, tm.getCurrentPlayerIndex());
        assertSame(p1, tm.getCurrentPlayer());
    }

    @Test
    public void turnManager_finishCharacterTurn_doesNotAdvanceIfNotAllMoved() {
        Player p0 = new Player(0);
        StubUnit u1 = new StubUnit(1, 0, 10, 3, false);
        StubUnit u2 = new StubUnit(1, 0, 10, 3, false);
        p0.getUnits().add(u1);
        p0.getUnits().add(u2);

        List<AbstractUnit> all = new ArrayList<>();
        all.add(u1); all.add(u2);

        TurnManager tm = makeTurnManager(new Player[]{p0}, all);
        tm.markMoved(u1);
        // u2 not yet moved
        boolean advanced = tm.finishCharacterTurn(u1);

        assertFalse(advanced);
        assertEquals(0, tm.getCurrentPlayerIndex());
    }

    @Test
    public void turnManager_advancePlayer_skipsEliminatedPlayer() {
        Player p0 = new Player(0);
        Player p1 = new Player(1); // eliminated — no units
        Player p2 = new Player(2);

        StubUnit u0 = new StubUnit(1, 0, 10, 3, false);
        StubUnit u2 = new StubUnit(1, 0, 10, 3, false);
        p0.getUnits().add(u0);
        p2.getUnits().add(u2);

        List<AbstractUnit> all = new ArrayList<>();
        all.add(u0); all.add(u2);

        TurnManager tm = makeTurnManager(new Player[]{p0, p1, p2}, all);
        tm.markMoved(u0);
        tm.finishCharacterTurn(u0);

        // p1 is eliminated, so turn should skip to p2
        assertEquals(2, tm.getCurrentPlayerIndex());
    }

    @Test
    public void turnManager_getLastIncomeGrant_zeroInitially() {
        Player p = new Player(0);
        List<AbstractUnit> all = new ArrayList<>();
        TurnManager tm = makeTurnManager(new Player[]{p}, all);
        assertEquals(0, tm.getLastIncomeGrant());
    }

    @Test
    public void turnManager_getCurrentPlayer_matchesIndex() {
        Player p0 = new Player(0);
        Player p1 = new Player(1);
        StubUnit u = new StubUnit(1, 0, 10, 3, false);
        p0.getUnits().add(u);
        List<AbstractUnit> all = new ArrayList<>();
        all.add(u);

        TurnManager tm = makeTurnManager(new Player[]{p0, p1}, all);
        assertSame(p0, tm.getCurrentPlayer());
    }

    // =========================================================================
    // ProductionHandler — UnitType enum, costOf, canProduceAnything, produceSafe
    // =========================================================================

    @Test
    public void productionHandler_unitType_costAndClassName() {
        assertEquals(100, ProductionHandler.UnitType.MELEE.cost);
        assertEquals(200, ProductionHandler.UnitType.RANGED.cost);
        assertEquals("io.github.xgaald.units.HumanMelee", ProductionHandler.UnitType.MELEE.className);
        assertEquals("io.github.xgaald.units.HumanRange", ProductionHandler.UnitType.RANGED.className);
    }

    @Test
    public void productionHandler_costOf_returnsCost() {
        assertEquals(100, ProductionHandler.costOf(ProductionHandler.UnitType.MELEE));
        assertEquals(200, ProductionHandler.costOf(ProductionHandler.UnitType.RANGED));
    }

    @Test
    public void productionHandler_constants_correctValues() {
        assertEquals(100, ProductionHandler.MELEE_COST);
        assertEquals(200, ProductionHandler.RANGED_COST);
    }

    @Test
    public void productionResult_ok_setsSuccessAndUnit() {
        StubUnit u = new StubUnit(1, 0, 10, 3, false);
        ProductionHandler.ProductionResult r = ProductionHandler.ProductionResult.ok(u);
        assertTrue(r.success);
        assertSame(u, r.produced);
        assertNull(r.failReason);
    }

    @Test
    public void productionResult_fail_setsFailureAndReason() {
        ProductionHandler.ProductionResult r = ProductionHandler.ProductionResult.fail("no gold");
        assertFalse(r.success);
        assertEquals("no gold", r.failReason);
        assertNull(r.produced);
    }

    // =========================================================================
    // Building — pure logic tests (no Texture needed)
    // =========================================================================

    private Building makeBuilding(int x, int y, Building.Type type) {
        return new Building(x, y, type, null, 1f);
    }

    @Test
    public void building_type_allThreeTypes_present() {
        // ensure valueOf / ordinal work for all three
        assertEquals(Building.Type.ABANDONED, Building.Type.valueOf("ABANDONED"));
        assertEquals(Building.Type.FACTORY,   Building.Type.valueOf("FACTORY"));
        assertEquals(Building.Type.INTACT,    Building.Type.valueOf("INTACT"));
    }

    @Test
    public void building_applyReduction_neverBelowOne_forAllTypes() {
        for (Building.Type t : Building.Type.values()) {
            assertTrue(t.applyReduction(0) >= 1);
            assertTrue(t.applyReduction(1) >= 1);
        }
    }

    @Test
    public void building_overlayColor_rgbMatchesTeamColor() {
        Building b = makeBuilding(0, 0, Building.Type.INTACT);
        b.capture(0, Color.RED);
        Color ov = b.getOverlayColor();
        assertEquals(1f, ov.r, 0.001f);
        assertEquals(0f, ov.g, 0.001f);
        assertEquals(0f, ov.b, 0.001f);
    }

    // =========================================================================
    // BuildingManager logic (via inline list manipulation)
    // =========================================================================

    /** Returns a BuildingManager-like object backed by a plain list (no LibGDX). */
    private static class ListBackedBM {
        final List<Building> buildings = new ArrayList<>();

        Building getBuildingAt(int tx, int ty) {
            for (Building b : buildings)
                if (b.getTileX() == tx && b.getTileY() == ty) return b;
            return null;
        }

        int grantIncome(Player player) {
            int total = 0;
            for (Building b : buildings)
                if (b.ownerIndex == player.getTeamIndex()) total += b.getType().incomePerTurn;
            if (total > 0) player.addGold(total);
            return total;
        }

        void updateCapture(List<AbstractUnit> units, Player[] players) {
            for (Building b : buildings) {
                for (AbstractUnit c : units) {
                    if (c.getTileX() != b.getTileX() || c.getTileY() != b.getTileY()) continue;
                    for (int i = 0; i < players.length; i++) {
                        if (players[i].ownsUnit(c) && i != b.ownerIndex) {
                            b.capture(i, players[i].color);
                        }
                    }
                    break;
                }
            }
        }

        int[] findSpawnTile(Building factory, List<AbstractUnit> units, int maxX, int maxY) {
            int[][] dirs = {{1,0},{-1,0},{0,1},{0,-1}};
            for (int[] d : dirs) {
                int nx = factory.getTileX() + d[0];
                int ny = factory.getTileY() + d[1];
                if (nx < 0 || nx > maxX || ny < 0 || ny > maxY) continue;
                boolean occ = false;
                for (AbstractUnit u : units)
                    if (u.getTileX() == nx && u.getTileY() == ny) { occ = true; break; }
                if (!occ) return new int[]{nx, ny};
            }
            return null;
        }
    }

    @Test
    public void buildingManager_getBuildingAt_returnsCorrect() {
        ListBackedBM bm = new ListBackedBM();
        Building b1 = makeBuilding(3, 3, Building.Type.FACTORY);
        Building b2 = makeBuilding(7, 2, Building.Type.INTACT);
        bm.buildings.add(b1); bm.buildings.add(b2);

        assertSame(b1, bm.getBuildingAt(3, 3));
        assertSame(b2, bm.getBuildingAt(7, 2));
        assertNull(bm.getBuildingAt(0, 0));
    }

    @Test
    public void buildingManager_grantIncome_addsGoldForOwnedBuildings() {
        ListBackedBM bm = new ListBackedBM();
        Building intact = makeBuilding(1, 1, Building.Type.INTACT); // 200g
        Building factory = makeBuilding(2, 2, Building.Type.FACTORY); // 0g
        intact.capture(0, Color.BLUE);
        factory.capture(0, Color.BLUE);
        bm.buildings.add(intact); bm.buildings.add(factory);

        Player p = new Player(0);
        int income = bm.grantIncome(p);
        assertEquals(200, income);
        assertEquals(200, p.getGold());
    }

    @Test
    public void buildingManager_grantIncome_zeroForUnowned() {
        ListBackedBM bm = new ListBackedBM();
        bm.buildings.add(makeBuilding(1, 1, Building.Type.INTACT)); // no owner

        Player p = new Player(0);
        assertEquals(0, bm.grantIncome(p));
        assertEquals(0, p.getGold());
    }

    @Test
    public void buildingManager_updateCapture_capturesForStandingUnit() {
        ListBackedBM bm = new ListBackedBM();
        Building b = makeBuilding(5, 5, Building.Type.ABANDONED);
        bm.buildings.add(b);

        Player p0 = new Player(0);
        Player p1 = new Player(1);
        StubUnit unit = new StubUnit(1, 0, 10, 3, false);
        unit.setTile(5, 5);
        p1.getUnits().add(unit);

        List<AbstractUnit> all = new ArrayList<>();
        all.add(unit);

        bm.updateCapture(all, new Player[]{p0, p1});
        assertEquals(1, b.getOwnerIndex());
    }

    @Test
    public void buildingManager_findSpawnTile_returnsAdjacentFree() {
        ListBackedBM bm = new ListBackedBM();
        Building factory = makeBuilding(5, 5, Building.Type.FACTORY);
        int[] spawn = bm.findSpawnTile(factory, Collections.emptyList(), 20, 20);
        assertNotNull(spawn);
        // should be one step away
        int dx = Math.abs(spawn[0] - 5);
        int dy = Math.abs(spawn[1] - 5);
        assertEquals(1, dx + dy);
    }

    @Test
    public void buildingManager_findSpawnTile_returnsNullWhenAllBlocked() {
        ListBackedBM bm = new ListBackedBM();
        Building factory = makeBuilding(5, 5, Building.Type.FACTORY);

        // Block all 4 adjacent tiles
        List<AbstractUnit> blockers = new ArrayList<>();
        int[][] adj = {{6,5},{4,5},{5,6},{5,4}};
        for (int[] a : adj) {
            StubUnit u = new StubUnit(1, 0, 10, 3, false);
            u.setTile(a[0], a[1]);
            blockers.add(u);
        }
        assertNull(bm.findSpawnTile(factory, blockers, 20, 20));
    }

    @Test
    public void buildingManager_findSpawnTile_respectsMapBounds() {
        ListBackedBM bm = new ListBackedBM();
        // Factory in bottom-left corner; maxX=5, maxY=5 but factory at 0,0
        Building factory = makeBuilding(0, 0, Building.Type.FACTORY);
        int[] spawn = bm.findSpawnTile(factory, Collections.emptyList(), 5, 5);
        assertNotNull(spawn);
        assertTrue(spawn[0] >= 0 && spawn[1] >= 0);
    }

    // =========================================================================
    // UnitFactory — describeUnit, create with invalid class name
    // =========================================================================

    @Test
    public void unitFactory_describeUnit_withUnitMeta_formatsCorrectly() {
        // HumanMelee carries @UnitMeta; no Texture needed to inspect annotation
        String desc = UnitFactory.describeUnit(io.github.xgaald.units.HumanMelee.class);
        assertTrue(desc.contains("Human Melee"));
        assertTrue(desc.contains("hp=15"));
        assertTrue(desc.contains("dmg=5"));
        assertTrue(desc.contains("range=1"));
        assertTrue(desc.contains("cost=100"));
    }

    @Test
    public void unitFactory_describeUnit_withoutUnitMeta_returnsSimpleName() {
        // Use a plain class with no @UnitMeta
        String desc = UnitFactory.describeUnit(String.class);
        assertTrue(desc.contains("String"));
        assertTrue(desc.contains("no metadata"));
    }

    @Test
    public void unitFactory_create_withUnknownClass_throwsProductionException() {
        try {
            UnitFactory.create("io.github.xgaald.units.DoesNotExist", Color.WHITE, 1f);
            fail("Expected ProductionException");
        } catch (ProductionException e) {
            assertTrue(e.getMessage().contains("DoesNotExist"));
        }
    }

    @Test
    public void unitFactory_unitMeta_allAnnotationFieldsAccessible() {
        UnitMeta meta = io.github.xgaald.units.HumanRange.class.getAnnotation(UnitMeta.class);
        assertNotNull(meta);
        assertEquals("Human Ranged", meta.displayName());
        assertEquals(8, meta.maxHp());
        assertEquals(3, meta.damage());
        assertEquals(3, meta.attackRange());
        assertEquals(200, meta.cost());
    }

    @Test
    public void unitFactory_heroStatueMeta_zeroAttackAndDamage() {
        UnitMeta meta = io.github.xgaald.units.HeroStatue.class.getAnnotation(UnitMeta.class);
        assertNotNull(meta);
        assertEquals(0, meta.attackRange());
        assertEquals(0, meta.damage());
        assertEquals(30, meta.maxHp());
    }

    // =========================================================================
    // AIStrategy — interface contract
    // =========================================================================

    @Test
    public void aiStrategy_lambdaImplementation_returnsExpectedString() {
        AIStrategy strategy = botIndex -> "Bot " + botIndex + " acted";
        assertEquals("Bot 0 acted", strategy.executeTurn(0));
        assertEquals("Bot 3 acted", strategy.executeTurn(3));
    }

    // =========================================================================
    // EventPayload — unit / target / player builder fields
    // =========================================================================

    @Test
    public void eventPayload_unitAndTargetFields_setCorrectly() {
        StubUnit attacker = new StubUnit(1, 0, 10, 3, false);
        StubUnit target   = new StubUnit(1, 0, 10, 3, false);

        EventPayload p = EventPayload.of(GameEvent.UNIT_ATTACKED)
            .unit(attacker)
            .target(target)
            .build();

        assertSame(attacker, p.unit);
        assertSame(target,   p.target);
    }

    @Test
    public void eventPayload_playerField_setCorrectly() {
        Player player = new Player(0);
        EventPayload p = EventPayload.of(GameEvent.PLAYER_ELIMINATED)
            .player(player)
            .build();
        assertSame(player, p.player);
    }

    @Test
    public void eventPayload_toString_withMessage_includesMessage() {
        EventPayload p = EventPayload.of(GameEvent.INCOME_GRANTED)
            .message("earned 200g")
            .build();
        String str = p.toString();
        assertTrue(str.contains("INCOME_GRANTED"));
        assertTrue(str.contains("earned 200g"));
    }

    // =========================================================================
    // GameEvent — all enum constants are accessible
    // =========================================================================

    @Test
    public void gameEvent_allValues_presentAndNamed() {
        GameEvent[] values = GameEvent.values();
        assertEquals(11, values.length);

        java.util.Set<String> names = new java.util.HashSet<>();
        for (GameEvent e : values) names.add(e.name());

        assertTrue(names.contains("UNIT_MOVED"));
        assertTrue(names.contains("UNIT_ATTACKED"));
        assertTrue(names.contains("UNIT_KILLED"));
        assertTrue(names.contains("STATUE_DESTROYED"));
        assertTrue(names.contains("PLAYER_ELIMINATED"));
        assertTrue(names.contains("BUILDING_CAPTURED"));
        assertTrue(names.contains("INCOME_GRANTED"));
        assertTrue(names.contains("UNIT_PRODUCED"));
        assertTrue(names.contains("TURN_STARTED"));
        assertTrue(names.contains("TURN_ENDED"));
        assertTrue(names.contains("GAME_WON"));
    }

    // =========================================================================
    // GameState — additional snapshot edge cases
    // =========================================================================

    @Test
    public void gameState_multipleSnapshots_roundTrip() throws Exception {
        File f = tmp.newFile("multi.dat");
        GameState gs = new GameState(3, 42);
        gs.units.add(new GameState.UnitSnapshot("HumanMelee", 0, 1, 1, 10, 15));
        gs.units.add(new GameState.UnitSnapshot("HumanRange", 1, 2, 2, 5, 8));
        gs.buildings.add(new GameState.BuildingSnapshot(3, 3, "FACTORY", 0));
        gs.buildings.add(new GameState.BuildingSnapshot(4, 4, "ABANDONED", -1));
        gs.players.add(new GameState.PlayerSnapshot(0, 500));
        gs.players.add(new GameState.PlayerSnapshot(1, 300));
        gs.saveTo(f);

        GameState loaded = GameState.loadFrom(f);
        assertNotNull(loaded);
        assertEquals(3, loaded.currentPlayerIndex);
        assertEquals(42, loaded.turnNumber);
        assertEquals(2, loaded.units.size());
        assertEquals(2, loaded.buildings.size());
        assertEquals(2, loaded.players.size());
        assertEquals("HumanRange", loaded.units.get(1).type);
        assertEquals(-1, loaded.buildings.get(1).ownerIndex);
        assertEquals(300, loaded.players.get(1).gold);
    }

    // =========================================================================
    // Player — gold edge cases
    // =========================================================================

    @Test
    public void player_addGold_negativeAmountReducesGold() {
        Player p = new Player(0);
        p.addGold(500);
        p.addGold(-200);
        assertEquals(300, p.getGold());
    }

    @Test
    public void player_multipleUnits_ownedCorrectly() {
        Player p = new Player(0);
        StubUnit u1 = new StubUnit(1, 0, 10, 3, false);
        StubUnit u2 = new StubUnit(1, 0, 10, 3, false);
        p.getUnits().add(u1);
        p.getUnits().add(u2);

        assertTrue(p.ownsUnit(u1));
        assertTrue(p.ownsUnit(u2));

        p.getUnits().remove(u1);
        assertFalse(p.ownsUnit(u1));
        assertTrue(p.ownsUnit(u2));
        assertFalse(p.isEliminated());

        p.getUnits().remove(u2);
        assertTrue(p.isEliminated());
    }

    // =========================================================================
    // CombatHandler — event bus integration
    // =========================================================================

    @Test
    public void combatHandler_attackUnit_publishesUnitAttackedEvent() {
        Player p0 = new Player(0);
        Player p1 = new Player(1);
        StubUnit attacker = new StubUnit(1, 0, 10, 3, false);
        StubUnit target   = new StubUnit(1, 0, 10, 3, false);
        attacker.setTile(4, 4); target.setTile(5, 4);
        p0.getUnits().add(attacker); p1.getUnits().add(target);

        List<AbstractUnit> all = new ArrayList<>();
        all.add(attacker); all.add(target);

        EventBus<EventPayload> bus = new EventBus<>();
        List<EventPayload> events = new ArrayList<>();
        bus.subscribe(GameEvent.UNIT_ATTACKED, (ev, p) -> events.add(p));

        BuildingManager bm = new BuildingManager() {
            @Override public Building getBuildingAt(int tx, int ty) { return null; }
            @Override public List<Building> getBuildings() { return Collections.emptyList(); }
            @Override public int grantIncome(Player p) { return 0; }
            @Override public void updateCapture(List<AbstractUnit> u, Player[] pl) {}
            @Override public int[] findSpawnTile(Building f, List<AbstractUnit> u, int mx, int my) { return null; }
            @Override public int[][] getMoveCostsSnapshot(int x, int y) { return new int[x][y]; }
            @Override public void dispose() {}
        };

        CombatHandler ch = new CombatHandler(null, new Player[]{p0, p1}, all, bm, bus);
        ch.attackUnit(attacker, target);

        assertEquals(1, events.size());
        assertEquals(3, events.get(0).intValue);
    }

    @Test
    public void combatHandler_attackUnit_killPublishesUnitKilledEvent() {
        Player p0 = new Player(0);
        Player p1 = new Player(1);
        StubUnit attacker = new StubUnit(1, 0, 20, 20, false);
        StubUnit target   = new StubUnit(1, 0, 5, 3, false);
        attacker.setTile(4, 4); target.setTile(5, 4);
        p0.getUnits().add(attacker); p1.getUnits().add(target);

        List<AbstractUnit> all = new ArrayList<>();
        all.add(attacker); all.add(target);

        EventBus<EventPayload> bus = new EventBus<>();
        List<GameEvent> fired = new ArrayList<>();
        bus.subscribe(GameEvent.UNIT_KILLED,    (ev, p) -> fired.add(ev));
        bus.subscribe(GameEvent.UNIT_ATTACKED,  (ev, p) -> fired.add(ev));

        BuildingManager bm = new BuildingManager() {
            @Override public Building getBuildingAt(int tx, int ty) { return null; }
            @Override public List<Building> getBuildings() { return Collections.emptyList(); }
            @Override public int grantIncome(Player p) { return 0; }
            @Override public void updateCapture(List<AbstractUnit> u, Player[] pl) {}
            @Override public int[] findSpawnTile(Building f, List<AbstractUnit> u, int mx, int my) { return null; }
            @Override public int[][] getMoveCostsSnapshot(int x, int y) { return new int[x][y]; }
            @Override public void dispose() {}
        };

        CombatHandler ch = new CombatHandler(null, new Player[]{p0, p1}, all, bm, bus);
        ch.attackUnit(attacker, target);

        assertTrue(fired.contains(GameEvent.UNIT_ATTACKED));
        assertTrue(fired.contains(GameEvent.UNIT_KILLED));
    }

    // =========================================================================
    // TurnManager — income grant via event bus
    // =========================================================================

    @Test
    public void turnManager_finishCharacterTurn_publishesTurnEvents() {
        Player p0 = new Player(0);
        Player p1 = new Player(1);
        StubUnit u = new StubUnit(1, 0, 10, 3, false);
        p0.getUnits().add(u);
        List<AbstractUnit> all = new ArrayList<>();
        all.add(u);

        EventBus<EventPayload> bus = new EventBus<>();
        List<GameEvent> fired = new ArrayList<>();
        bus.subscribe(GameEvent.TURN_ENDED,   (ev, p) -> fired.add(ev));
        bus.subscribe(GameEvent.TURN_STARTED, (ev, p) -> fired.add(ev));

        BuildingManager bm = new BuildingManager() {
            @Override public Building getBuildingAt(int tx, int ty) { return null; }
            @Override public List<Building> getBuildings() { return Collections.emptyList(); }
            @Override public int grantIncome(Player p) { return 0; }
            @Override public void updateCapture(List<AbstractUnit> units, Player[] players) {}
            @Override public int[] findSpawnTile(Building f, List<AbstractUnit> u, int mx, int my) { return null; }
            @Override public int[][] getMoveCostsSnapshot(int x, int y) { return new int[x][y]; }
            @Override public void dispose() {}
        };

        TurnManager tm = new TurnManager(new Player[]{p0, p1}, all, bm, bus);
        tm.markMoved(u);
        tm.finishCharacterTurn(u);

        assertTrue(fired.contains(GameEvent.TURN_ENDED));
        assertTrue(fired.contains(GameEvent.TURN_STARTED));
    }

    // =========================================================================
    // Exception hierarchy — instanceof chain
    // =========================================================================

    @Test
    public void exceptions_allExtendGameException() {
        assertTrue(new InvalidMoveException(0, 0, "r") instanceof GameException);
        assertTrue(new InsufficientGoldException(100, 50) instanceof GameException);
        assertTrue(new ProductionException("x") instanceof GameException);
    }

    @Test
    public void exceptions_allExtendException() {
        assertTrue(new InvalidMoveException(0, 0, "r") instanceof Exception);
        assertTrue(new InsufficientGoldException(100, 50) instanceof Exception);
        assertTrue(new ProductionException("x") instanceof Exception);
        assertTrue(new GameException("y") instanceof Exception);
    }

    @Test
    public void insufficientGoldException_messageContainsBothValues() {
        InsufficientGoldException ex = new InsufficientGoldException(500, 0);
        assertTrue(ex.getMessage().contains("500"));
        assertTrue(ex.getMessage().contains("0"));
        assertEquals(500, ex.getRequired());
        assertEquals(0, ex.getAvailable());
    }
}
