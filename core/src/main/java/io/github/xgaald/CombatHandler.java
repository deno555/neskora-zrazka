package io.github.xgaald;

import io.github.xgaald.events.EventBus;
import io.github.xgaald.events.EventPayload;
import io.github.xgaald.events.GameEvent;
import io.github.xgaald.units.HeroStatue;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * Spracováva všetky bojové interakcie.
 */
public class CombatHandler {

    private static final Logger combatHandlerLog = Logger.getLogger(CombatHandler.class.getName());

    private final Player[] players;
    private final List<AbstractUnit> allUnits;
    private final BuildingManager buildingManager;
    private final Main game;
    private final EventBus<EventPayload> eventBus;


    /**
     * Vytvorí spracovateľa boja.
     *
     * @param game hlavná trieda hry
     * @param players všetci hráči
     * @param allUnits všetky jednotky
     * @param buildingManager správca budov
     * @param eventBus zberač udalostí
     */
    public CombatHandler(Main game, Player[] players, List<AbstractUnit> allUnits, BuildingManager buildingManager, EventBus<EventPayload> eventBus) {
        this.game = game;
        this.players = players;
        this.allUnits = allUnits;
        this.buildingManager = buildingManager;
        this.eventBus = eventBus;
    }


    /**
     * Má útočník nepriateľov v dosahu?
     *
     * @param attacker útočník
     * @param currentPlayerIndex index útočiaceho hráča
     * @return true ak existuje cieľ
     */
    public boolean hasAttackableEnemies(AbstractUnit attacker, int currentPlayerIndex) {
        Player currentTeam = players[currentPlayerIndex];
        return allUnits.stream().filter(u -> !currentTeam.ownsUnit(u)).anyMatch(u -> attacker.canAttackTile(u.getTileX(), u.getTileY()));
    }

    /**
     * Vráti nepriateľa na dlaždici.
     *
     * @param tx stĺpec dlaždice
     * @param ty riadok dlaždice
     * @param currentPlayerIndex index hráča
     * @return nepriateľská jednotka alebo null
     */
    public AbstractUnit getEnemyAt(int tx, int ty, int currentPlayerIndex) {
        Player currentTeam = players[currentPlayerIndex];
        return allUnits.stream().filter(u -> !currentTeam.ownsUnit(u))
            .filter(u -> u.getTileX() == tx && u.getTileY() == ty).findFirst().orElse(null);
    }

    /**
     * Vykoná útok jednotky na cieľ.
     *
     * @param attacker útočník
     * @param target cieľ
     * @return výsledok útoku
     */
    public AttackResult attackUnit(AbstractUnit attacker, AbstractUnit target) {
        int rawDamage = attacker.getDamage();
        Building shelter = buildingManager.getBuildingAt(target.getTileX(), target.getTileY());
        int effectiveDamage = (shelter != null) ? shelter.getType().applyReduction(rawDamage) : rawDamage;

        boolean died = target.takeDamage(effectiveDamage, attacker.getUnitTypeName());

        eventBus.publish(GameEvent.UNIT_ATTACKED,
            EventPayload.of(GameEvent.UNIT_ATTACKED).unit(attacker).target(target).intValue(effectiveDamage)
                .building(shelter).build());

        if (!died) {
            return new AttackResult(false, false, null, effectiveDamage, shelter);
        }

        Player owner = findOwner(target);

        if (target instanceof HeroStatue && owner != null) {
            eliminatePlayer(owner);
            combatHandlerLog.info("HeroStatue destroyed — player eliminated");
            eventBus.publish(GameEvent.STATUE_DESTROYED, EventPayload.of(GameEvent.STATUE_DESTROYED).player(owner).unit(attacker).target(target).build());
            return new AttackResult(true, true, owner, effectiveDamage, shelter);
        } else {
            removeUnit(target);
            combatHandlerLog.info(target.getUnitTypeName() + " killed");
            eventBus.publish(GameEvent.UNIT_KILLED,
                EventPayload.of(GameEvent.UNIT_KILLED).unit(attacker).target(target).intValue(effectiveDamage).build());
            return new AttackResult(true, false, null, effectiveDamage, shelter);
        }
    }

    /** Odstráni hráča zo hry. */
    private void eliminatePlayer(Player loser) {
        new ArrayList<>(loser.getUnits()).forEach(u -> allUnits.remove(u));
        loser.getUnits().clear();

        eventBus.publish(GameEvent.PLAYER_ELIMINATED, EventPayload.of(GameEvent.PLAYER_ELIMINATED).player(loser).build());

        checkWinCondition();
    }

    /**
     * Odstráni jednotku zo zoznamov.
     */
    public void removeUnit(AbstractUnit target) {
        for (Player p : players) p.getUnits().remove(target);
        allUnits.remove(target);
    }

    /** Nájde vlastníka jednotky. */
    private Player findOwner(AbstractUnit u) {
        for (Player p : players) {
            if (p.ownsUnit(u)) return p;
        }
        return null;
    }

    /** Skontroluje víťaznú podmienku. */
    private void checkWinCondition() {
        long aliveCount = java.util.Arrays.stream(players).filter(p -> !p.isEliminated()).count();

        if (aliveCount == 1) {
            java.util.Arrays.stream(players).filter(p -> !p.isEliminated()).findFirst().ifPresent(winner -> {
                    int idx = indexOf(winner);
                    eventBus.publish(GameEvent.GAME_WON, EventPayload.of(GameEvent.GAME_WON).player(winner).intValue(idx).build());
                    game.setScreen(new WinScreen(game, winner, idx));
            });
        }
    }

    /** Vráti index hráča. */
    private int indexOf(Player p) {
        for (int i = 0; i < players.length; i++) if (players[i] == p) return i;
        return -1;
    }


    /**
     * Výsledok útoku.
     */
    public static class AttackResult {
        /**
         * Bola jednotka zabitá?
         */
        public final boolean killed;

        /**
         * Bola zničená socha?
         */
        public final boolean statueDestroyed;

        /**
         * Eliminovaný hráč.
         */
        public final Player eliminatedPlayer;

        /**
         * Efektívne poškodenie.
         */
        public final int effectiveDamage;

        /**
         * Úkrytová budova.
         */
        public final Building shelter;

        /**
         * Vytvorí výsledok útoku.
         *
         * @param killed bola zabitá
         * @param statueDestroyed bola zničená socha
         * @param eliminatedPlayer eliminovaný hráč
         * @param effectiveDamage efektívne poškodenie
         * @param shelter úkryt
         */
        AttackResult(boolean killed, boolean statueDestroyed, Player eliminatedPlayer, int effectiveDamage, Building shelter) {
            this.killed = killed;
            this.statueDestroyed = statueDestroyed;
            this.eliminatedPlayer = eliminatedPlayer;
            this.effectiveDamage = effectiveDamage;
            this.shelter = shelter;
        }
    }
}
