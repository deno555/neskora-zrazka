package io.github.xgaald;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.viewport.FitViewport;
import io.github.xgaald.events.EventBus;
import io.github.xgaald.events.EventPayload;
import io.github.xgaald.events.GameEvent;
import io.github.xgaald.exceptions.InsufficientGoldException;
import io.github.xgaald.exceptions.InvalidMoveException;
import io.github.xgaald.exceptions.ProductionException;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;

/**
 * Spracováva vstup a riadi herné fázy.
 */
public class GameInput {

    private static final Logger gameInputLog = Logger.getLogger(GameInput.class.getName());

    /**
     * Herné fázy.
     */
    public enum Phase {
        movePhase,
        menuPhase,
        attackPhase,
        factoryPhase,
        botThinking
    }

    private final Main game;
    private final FitViewport viewport;
    private final Player[] players;
    private final List<AbstractUnit> allUnits;
    private final GameScreen screen;
    private final float tileSizeScale;
    private final int moveRange;

    private final TurnManager turnManager;
    private final CombatHandler combat;
    private final BuildingManager buildingManager;
    private final ProductionHandler production;
    private final BotAI botAI;
    private final EventBus<EventPayload> eventBus;

    private final boolean[] isBot;

    private GameRenderer renderer;

    private AbstractUnit selectedUnit = null;
    private Phase phase = Phase.movePhase;
    private AbstractUnit pendingActionUnit = null;
    private int[] pendingMoveTarget = null;
    private Building activeFactory = null;


    private final AtomicBoolean botRunning = new AtomicBoolean(false);
    private final AtomicReference<String> botResult = new AtomicReference<>(null);

    private static final float botDisplayDelay = 0.35f;
    private float botDisplayTimer = 0f;

    public GameInput(Main game, FitViewport viewport, Player[] players, List<AbstractUnit> allUnits, GameScreen screen, float tileSizeScale, int moveRange,
                     BuildingManager buildingManager, int numHumans, EventBus<EventPayload> eventBus) {
        this.game = game;
        this.viewport = viewport;
        this.players = players;
        this.allUnits = allUnits;
        this.screen = screen;
        this.tileSizeScale = tileSizeScale;
        this.moveRange = moveRange;
        this.buildingManager = buildingManager;
        this.eventBus = eventBus;

        this.turnManager = new TurnManager(players, allUnits, buildingManager, eventBus);
        this.combat = new CombatHandler(game, players, allUnits, buildingManager, eventBus);
        this.production = new ProductionHandler(buildingManager, turnManager, mapBorderX(), mapBorderY(), tileSizeScale, eventBus);

        isBot = new boolean[players.length];
        for (int i = numHumans; i < players.length; i++) isBot[i] = true;

        this.botAI = new BotAI(players, allUnits, buildingManager, turnManager, combat, production,
            tileSizeScale, mapBorderX(), mapBorderY(), moveRange, buildingManager.getMoveCostsSnapshot(
                (int)(viewport.getWorldWidth() / tileSizeScale),
                (int)(GameScreen.mapHeight / tileSizeScale)));

        subscribeHudObserver();
    }

    /** Prihlási pozorovateľa HUD. */
    private void subscribeHudObserver() {
        eventBus.subscribe(GameEvent.UNIT_KILLED, (ev, p) -> logAction(teamName(turnManager.getCurrentPlayerIndex()) + " killed a unit!"));

        eventBus.subscribe(GameEvent.STATUE_DESTROYED, (ev, p) -> {
            int idx = indexOf(p.player);
            String loser = idx >= 0 ? teamName(idx) : "a player";
            logAction(teamName(turnManager.getCurrentPlayerIndex()) + " destroyed " + loser + "'s statue!");
        });

        eventBus.subscribe(GameEvent.INCOME_GRANTED, (ev, p) -> {
            if (p.intValue > 0)
                logAction(teamName(turnManager.getCurrentPlayerIndex()) + " received +" + p.intValue + "g");
        });

        eventBus.subscribe(GameEvent.UNIT_PRODUCED, (ev, p) ->
            logAction(teamName(turnManager.getCurrentPlayerIndex())
                + " built " + p.unit.getUnitTypeName() + " (-" + p.intValue + "g)"));
    }

    public void setRenderer(GameRenderer renderer) { this.renderer = renderer; }


    /**
     * Spracuje vstup v aktuálnom ťahu.
     */
    public void process() {
        int cur = turnManager.getCurrentPlayerIndex();

        if (isBot[cur]) {
            handleBotTurn(cur);
            return;
        }

        if (phase == Phase.botThinking) {
            phase = Phase.movePhase;
            botResult.set(null);
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) { handleEscape(); return; }
        if (!Gdx.input.justTouched()) return;

        switch (phase) {
            case movePhase: handleMoveClick(screenToTile());break;
            case menuPhase: handleMenuClick();break;
            case attackPhase: handleAttackClick(screenToTile());break;
            case factoryPhase: handleFactoryMenuClick();break;
            default: break;
        }
    }

    /** Spracuje ťah bota vo vlákne. */
    private void handleBotTurn(int cur) {
        if (phase != Phase.botThinking) {
            phase = Phase.botThinking;
            botDisplayTimer = 0f;
            selectedUnit = null;
            pendingMoveTarget = null;
            pendingActionUnit = null;
            activeFactory = null;

            if (!botRunning.get()) {
                botRunning.set(true);
                botResult.set(null);

                Thread botThread = new Thread(() -> {
                    try {
                        String log = botAI.executeTurn(cur);
                        botResult.set(log != null ? log : "");
                    } catch (Exception ex) {
                        gameInputLog.warning("Bot AI exception: " + ex.getMessage());
                        botResult.set("");
                    } finally {
                        botRunning.set(false);
                    }
                }, "BotAI-Thread-" + cur);
                botThread.setDaemon(true);
                botThread.start();
            }
        }

        botDisplayTimer += Gdx.graphics.getDeltaTime();

        String result = botResult.get();
        if (result != null && !botRunning.get() && botDisplayTimer >= botDisplayDelay) {
            if (!result.isEmpty()) logAction(result);
            phase = Phase.movePhase;
        }
    }

    /** Spracuje stlačenie Escape. */
    private void handleEscape() {
        if (phase == Phase.attackPhase) { phase = Phase.menuPhase; return; }
        if (phase == Phase.factoryPhase) { phase = Phase.movePhase; activeFactory = null; return; }
        if (phase == Phase.menuPhase) { finishTurn(pendingActionUnit); return; }
        if (selectedUnit != null) { selectedUnit = null; pendingMoveTarget = null; }
    }

    /** Spracuje kliknutie vo fáze pohybu. */
    private void handleMoveClick(int[] tile) {
        int clickedX = tile[0], clickedY = tile[1];

        if (renderer != null) {
            float hx = Gdx.input.getX(), hy = Gdx.graphics.getHeight() - Gdx.input.getY();
            if (renderer.getHudRenderer().getSkipMoveBtnRect().contains(hx, hy)) {
                skipFullTurn(); return;
            }
        }

        Player currentTeam = turnManager.getCurrentPlayer();

        if (selectedUnit == null) {
            boolean selected = currentTeam.getUnits().stream().filter(u -> !u.isImmovable() && !turnManager.hasMoved(u))
                .filter(u -> u.getTileX() == clickedX && u.getTileY() == clickedY).findFirst()
                .map(u -> { selectedUnit = u; return true; }).orElse(false);

            if (!selected) {
                Building b = buildingManager.getBuildingAt(clickedX, clickedY);
                if (b != null && b.getType() == Building.Type.FACTORY && b.getOwnerIndex() == currentTeam.getTeamIndex()) {
                    activeFactory = b;
                    phase = Phase.factoryPhase;
                }
            }
            return;
        }

        if (clickedX == selectedUnit.getTileX() && clickedY == selectedUnit.getTileY()) {
            if (pendingMoveTarget != null && pendingMoveTarget[0] == selectedUnit.getTileX() && pendingMoveTarget[1] == selectedUnit.getTileY()) {
                pendingMoveTarget = null;
                turnManager.markMoved(selectedUnit);
                logAction(teamName(turnManager.getCurrentPlayerIndex()) + " stayed");
                AbstractUnit stayed = selectedUnit;
                selectedUnit = null;
                if (combat.hasAttackableEnemies(stayed, turnManager.getCurrentPlayerIndex())) {
                    pendingActionUnit = stayed; phase = Phase.menuPhase;
                } else finishTurn(stayed);
            } else {
                pendingMoveTarget = new int[]{selectedUnit.getTileX(), selectedUnit.getTileY()};
            }
            return;
        }

        boolean switched = currentTeam.getUnits().stream().filter(u -> !u.isImmovable() && u != selectedUnit && !turnManager.hasMoved(u))
            .filter(u -> u.getTileX() == clickedX && u.getTileY() == clickedY).findFirst()
            .map(u -> { selectedUnit = u; pendingMoveTarget = null; return true; }).orElse(false);
        if (switched) return;

        boolean validTarget = isInBounds(clickedX, clickedY) && !isOccupied(clickedX, clickedY) && renderer != null && renderer.canMoveTo(selectedUnit, clickedX, clickedY, allUnits);

        if (validTarget) {
            if (pendingMoveTarget != null && pendingMoveTarget[0] == clickedX && pendingMoveTarget[1] == clickedY) {
                pendingMoveTarget = null;
                selectedUnit.snapToTile(clickedX, clickedY, mapBorderX(), mapBorderY(), tileSizeScale);
                turnManager.markMoved(selectedUnit);
                logAction(teamName(turnManager.getCurrentPlayerIndex()) + " moved to (" + clickedX + "," + clickedY + ")");
                AbstractUnit justMoved = selectedUnit;
                selectedUnit = null;
                if (combat.hasAttackableEnemies(justMoved, turnManager.getCurrentPlayerIndex())) {
                    pendingActionUnit = justMoved; phase = Phase.menuPhase;
                } else finishTurn(justMoved);
            } else {
                pendingMoveTarget = new int[]{clickedX, clickedY};
            }
        } else {
            try {
                String reason = !isInBounds(clickedX, clickedY) ? "out of bounds" : isOccupied(clickedX, clickedY) ? "tile is occupied" : "outside move range";
                throw new InvalidMoveException(clickedX, clickedY, reason);
            } catch (InvalidMoveException e) {
                gameInputLog.warning("Invalid move: " + e.getMessage());
                logAction("Can't move there!");
            }
            pendingMoveTarget = null;
            selectedUnit = null;
        }
    }

    /** Preskočí celý ťah. */
    private void skipFullTurn() {
        Player t = turnManager.getCurrentPlayer();
        t.getUnits().stream().filter(u -> !u.isImmovable() && !turnManager.hasMoved(u)).forEach(turnManager::markMoved);
        logAction(teamName(turnManager.getCurrentPlayerIndex()) + " skipped turn");
        AbstractUnit any = t.getUnits().stream().filter(u -> !u.isImmovable()).findFirst().orElse(null);
        phase = Phase.movePhase; pendingActionUnit = null; selectedUnit = null;
        pendingMoveTarget = null; activeFactory = null;
        turnManager.finishCharacterTurn(any);
    }


    /** Spracuje kliknutie v menu. */
    private void handleMenuClick() {
        if (pendingActionUnit == null || renderer == null) { phase = Phase.movePhase; return; }
        float hx = Gdx.input.getX(), hy = Gdx.graphics.getHeight() - Gdx.input.getY();
        HudRenderer hud = renderer.getHudRenderer();
        if (hud.getAttackBtnRect().contains(hx, hy)) phase = Phase.attackPhase;
        else if (hud.getEndBtnRect().contains(hx, hy)) { finishTurn(pendingActionUnit); }
    }


    /** Spracuje kliknutie v útoku. */
    private void handleAttackClick(int[] tile) {
        if (pendingActionUnit == null) { phase = Phase.movePhase; return; }
        AbstractUnit target = combat.getEnemyAt(tile[0], tile[1], turnManager.getCurrentPlayerIndex());
        if (target != null && pendingActionUnit.canAttackTile(tile[0], tile[1])) {
            combat.attackUnit(pendingActionUnit, target);
            finishTurn(pendingActionUnit);
        }
    }

    /** Spracuje kliknutie v menu továrne. */
    private void handleFactoryMenuClick() {
        if (activeFactory == null || renderer == null) { phase = Phase.movePhase; return; }
        float hx = Gdx.input.getX(), hy = Gdx.graphics.getHeight() - Gdx.input.getY();
        HudRenderer hud = renderer.getHudRenderer();
        Player currentPlayer = turnManager.getCurrentPlayer();

        if (hud.getMeleeBtnRect().contains(hx, hy)) {
            tryProduce(currentPlayer, ProductionHandler.UnitType.MELEE);
        } else if (hud.getRangedBtnRect().contains(hx, hy)) {
            tryProduce(currentPlayer, ProductionHandler.UnitType.RANGED);
        } else if (hud.getCancelBtnRect().contains(hx, hy)) {
            phase = Phase.movePhase; activeFactory = null;
        }
    }

    /** Pokúsi sa vyprodukovať jednotku. */
    private void tryProduce(Player player, ProductionHandler.UnitType unitType) {
        try {
            production.produce(player, activeFactory, unitType, allUnits);
            phase = Phase.movePhase; activeFactory = null;
        } catch (InsufficientGoldException e) {
            logAction("Not enough gold! Need " + e.getRequired() + "g");
        } catch (ProductionException e) {
            logAction(e.getMessage());
        }
    }

    /** Ukončí ťah jednotky. */
    private void finishTurn(AbstractUnit u) {
        phase = Phase.movePhase; pendingActionUnit = null;
        selectedUnit = null; pendingMoveTarget = null; activeFactory = null;
        turnManager.finishCharacterTurn(u);
    }

    /** Zaznamená akciu do HUD. */
    private void logAction(String msg) {
        if (renderer != null) renderer.getHudRenderer().setLastAction(msg);
        gameInputLog.info("[HUD] " + msg);
    }

    /** Konvertuje obrazovkové súradnice na dlaždicu. */
    private int[] screenToTile() {
        Vector3 world = new Vector3(Gdx.input.getX(), Gdx.input.getY(), 0);
        viewport.getCamera().unproject(world,
            viewport.getScreenX(), viewport.getScreenY(),
            viewport.getScreenWidth(), viewport.getScreenHeight());
        return new int[]{
            MathUtils.floor(world.x / tileSizeScale),
            MathUtils.floor(world.y / tileSizeScale)
        };
    }

    /** Kontroluje hranice mapy. */
    private boolean isInBounds(int tx, int ty) {
        return tx >= 0 && tx <= mapBorderX() && ty >= 0 && ty <= mapBorderY();
    }

    /** Kontroluje obsadenosť dlaždice. */
    private boolean isOccupied(int tx, int ty) {
        return allUnits.stream().anyMatch(u -> u != selectedUnit && u.getTileX() == tx && u.getTileY() == ty);
    }

    /** Vráti hranicu mapy X. */
    private int mapBorderX() {
        return (int)(viewport.getWorldWidth() / tileSizeScale) - 1;
    }

    /** Vráti hranicu mapy Y. */
    private int mapBorderY() {
        return (int)(GameScreen.mapHeight / tileSizeScale) - 1;
    }

    /** Nájde index hráča. */
    private int indexOf(Player p) {
        for (int i = 0; i < players.length; i++) if (players[i] == p) return i;
        return -1;
    }

    /**
     * Názvy tímov pre log.
     */
    static final String[] logTeamNames = {"Blue", "Red", "Green", "Yellow"};

    /** Vráti názov tímu. */
    private String teamName(int idx) {
        return idx < logTeamNames.length ? logTeamNames[idx] : "Player " + (idx + 1);
    }

    public int getCurrentPlayerIndex() {
        return turnManager.getCurrentPlayerIndex();
    }

    public AbstractUnit getSelectedUnit() {
        return selectedUnit;
    }

    public Set<AbstractUnit> getMovedThisTurn() {
        return turnManager.getMovedThisTurn();
    }

    public Phase getPhase() {
        return phase;
    }

    public AbstractUnit getPendingActionUnit() {
        return pendingActionUnit;
    }

    public int[] getPendingMoveTarget() {
        return pendingMoveTarget;
    }

    public Building getActiveFactory() {
        return activeFactory;
    }
}
