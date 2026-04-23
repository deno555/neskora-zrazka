package io.github.xgaald;

import io.github.xgaald.events.EventBus;
import io.github.xgaald.events.EventPayload;
import io.github.xgaald.events.GameEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Spravuje poradie ťahov a stav pohybu jednotiek.
 */
public class TurnManager {

    private static final Logger turnManagerLog = Logger.getLogger(TurnManager.class.getName());

    private final Player[] players;
    private final List<AbstractUnit> allUnits;
    private final BuildingManager buildingManager;
    private final EventBus<EventPayload> eventBus;

    private int currentPlayerIndex = 0;
    private final Set<AbstractUnit> movedThisTurn = new HashSet<>();
    private int lastIncomeGrant = 0;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Vytvorí správcu ťahov.
     *
     * @param players všetci hráči
     * @param allUnits všetky jednotky
     * @param buildingManager správca budov
     * @param eventBus zberač udalostí
     */
    public TurnManager(Player[] players, List<AbstractUnit> allUnits, BuildingManager buildingManager, EventBus<EventPayload> eventBus) {
        this.players = players;
        this.allUnits = allUnits;
        this.buildingManager = buildingManager;
        this.eventBus = eventBus;
    }

    /**
     * Ukončí ťah jednotky. Po ukončení všetkých jednotiek posunie hráča.
     *
     * @param unit aktuálna jednotka
     * @return true ak sa ťah posunul
     */
    public boolean finishCharacterTurn(AbstractUnit unit) {
        Player currentTeam = players[currentPlayerIndex];

        boolean allMovableMoved = currentTeam.getUnits().stream().filter(u -> !u.isImmovable()).allMatch(movedThisTurn::contains);

        if (allMovableMoved) {
            movedThisTurn.forEach(u -> u.getSprite().setColor(currentTeam.getColor()));
            movedThisTurn.clear();

            buildingManager.updateCapture(allUnits, players);

            eventBus.publish(GameEvent.TURN_ENDED,
                EventPayload.of(GameEvent.TURN_ENDED).player(currentTeam)
                    .message(teamLabel(currentPlayerIndex) + " turn ended").build());

            advancePlayer();

            lastIncomeGrant = buildingManager.grantIncome(players[currentPlayerIndex]);

            eventBus.publish(GameEvent.TURN_STARTED,
                EventPayload.of(GameEvent.TURN_STARTED).player(players[currentPlayerIndex])
                    .intValue(lastIncomeGrant).message(teamLabel(currentPlayerIndex) + " turn started").build());

            turnManagerLog.info("Turn advanced to player " + currentPlayerIndex + " (+" + lastIncomeGrant + "g income)");
            return true;
        }
        return false;
    }

    /**
     * Označí jednotku ako pohnutú.
     */
    public void markMoved(AbstractUnit u) {
        if (u.isImmovable()) return;
        movedThisTurn.add(u);
        u.getSprite().setColor(0f, 0f, 0f, 1f);
        turnManagerLog.fine(u.getUnitTypeName() + " at (" + u.getTileX() + "," + u.getTileY() + ") marked moved");
    }

    /**
     * Bola jednotka už pohnutá?
     */
    public boolean hasMoved(AbstractUnit u) {
        return u.isImmovable() || movedThisTurn.contains(u);
    }

    /** Posunie na ďalšieho hráča. */
    private void advancePlayer() {
        int safety = 0;
        do {
            currentPlayerIndex = (currentPlayerIndex + 1) % players.length;
            safety++;
        } while (players[currentPlayerIndex].isEliminated() && safety < players.length);
    }

    /** Vráti štítok tímu. */
    private static String teamLabel(int idx) {
        String[] names = {"Blue", "Red", "Green", "Yellow"};
        return idx < names.length ? names[idx] : "Player " + (idx + 1);
    }

    /**
     * Vráti index aktuálneho hráča.
     */
    public int getCurrentPlayerIndex() {
        return currentPlayerIndex;
    }

    /**
     * Vráti aktuálneho hráča.
     */
    public Player getCurrentPlayer() {
        return players[currentPlayerIndex];
    }

    /**
     * Vráti množinu pohnutých jednotiek.
     */
    public Set<AbstractUnit> getMovedThisTurn() {
        return movedThisTurn;
    }

    /**
     * Vráti posledný priznaný príjem.
     */
    public int getLastIncomeGrant() {
        return lastIncomeGrant;
    }
}
