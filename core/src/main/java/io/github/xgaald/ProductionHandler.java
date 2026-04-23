package io.github.xgaald;

import com.badlogic.gdx.graphics.Color;
import io.github.xgaald.events.EventBus;
import io.github.xgaald.events.EventPayload;
import io.github.xgaald.events.GameEvent;
import io.github.xgaald.exceptions.InsufficientGoldException;
import io.github.xgaald.exceptions.ProductionException;
import io.github.xgaald.util.UnitFactory;

import java.util.List;
import java.util.logging.Logger;

/**
 * Spracováva produkciu jednotiek v továrňach.
 */
public class ProductionHandler {

    private static final Logger productionHandlerLog = Logger.getLogger(ProductionHandler.class.getName());

    /**
     * Cena bojovníka.
     */
    public static final int MELEE_COST = 100;

    /**
     * Cena lukostrelca.
     */
    public static final int RANGED_COST = 200;

    /**
     * Typy jednotiek.
     */
    public enum UnitType {
        /**
         * Melee unit type.
         */
        MELEE ("io.github.xgaald.units.HumanMelee", MELEE_COST),
        /**
         * Ranged unit type.
         */
        RANGED("io.github.xgaald.units.HumanRange", RANGED_COST);

        /**
         * Názov triedy.
         */
        public final String className;

        /**
         * Cena jednotky.
         */
        public final int cost;

        UnitType(String className, int cost) {
            this.className = className;
            this.cost = cost;
        }
    }

    private final BuildingManager buildingManager;
    private final TurnManager turnManager;
    private final int mapBorderX;
    private final int mapBorderY;
    private final float tileSizeScale;
    private final EventBus<EventPayload> eventBus;

    /**
     * Vytvorí spracovateľa produkcie.
     *
     * @param buildingManager správca budov
     * @param turnManager správca ťahov
     * @param mapBorderX hranica mapy X
     * @param mapBorderY hranica mapy Y
     * @param tileSizeScale veľkosť dlaždice
     * @param eventBus zberač udalostí
     */
    public ProductionHandler(BuildingManager buildingManager, TurnManager turnManager, int mapBorderX, int mapBorderY,
                             float tileSizeScale, EventBus<EventPayload> eventBus) {
        this.buildingManager = buildingManager;
        this.turnManager = turnManager;
        this.mapBorderX = mapBorderX;
        this.mapBorderY = mapBorderY;
        this.tileSizeScale = tileSizeScale;
        this.eventBus = eventBus;
    }

    /**
     * Vyprodukuje jednotku v továrni.
     *
     * @param player hráč
     * @param factory továreň
     * @param unitType typ jednotky
     * @param allUnits všetky jednotky
     * @return nová jednotka
     * @throws ProductionException ak produkcia zlyhá
     * @throws InsufficientGoldException ak je málo zlata
     */
    public AbstractUnit produce(Player player, Building factory, UnitType unitType, List<AbstractUnit> allUnits)
        throws ProductionException, InsufficientGoldException {

        if (factory.getOwnerIndex() != player.getTeamIndex()) {
            throw new ProductionException("Not your factory");
        }

        int cost = unitType.cost;
        if (player.getGold() < cost) {
            throw new InsufficientGoldException(cost, player.getGold());
        }

        int[] spawnTile = buildingManager.findSpawnTile(factory, allUnits, mapBorderX, mapBorderY);
        if (spawnTile == null) {
            throw new ProductionException("No free tile next to factory");
        }

        Color teamColor = player.getColor();
        AbstractUnit newUnit = UnitFactory.create(unitType.className, teamColor, tileSizeScale);
        newUnit.snapToTile(spawnTile[0], spawnTile[1], mapBorderX, mapBorderY, tileSizeScale);

        player.getUnits().add(newUnit);
        allUnits.add(newUnit);
        player.addGold(-cost);
        turnManager.markMoved(newUnit);

        productionHandlerLog.info(player.getTeamIndex() + " produced " + unitType.name() + " at (" + spawnTile[0] + "," + spawnTile[1] + ")");

        eventBus.publish(GameEvent.UNIT_PRODUCED, EventPayload.of(GameEvent.UNIT_PRODUCED).unit(newUnit).player(player)
            .building(factory).intValue(cost).build());

        return newUnit;
    }

    /**
     * Bezpečná produkcia pre bota.
     *
     * @param player hráč
     * @param factory továreň
     * @param unitType typ jednotky
     * @param allUnits všetky jednotky
     * @return výsledok produkcie
     */
    public ProductionResult produceSafe(Player player, Building factory, UnitType unitType, List<AbstractUnit> allUnits) {
        try {
            AbstractUnit u = produce(player, factory, unitType, allUnits);
            return ProductionResult.ok(u);
        } catch (InsufficientGoldException | ProductionException e) {
            return ProductionResult.fail(e.getMessage());
        }
    }

    /**
     * Môže hráč čokoľvek vyprodukovať?
     */
    public boolean canProduceAnything(Player player, Building factory, List<AbstractUnit> allUnits) {
        if (factory.getOwnerIndex() != player.getTeamIndex()) return false;
        if (buildingManager.findSpawnTile(factory, allUnits, mapBorderX, mapBorderY) == null)
            return false;
        return player.getGold() >= MELEE_COST;
    }

    /**
     * Vráti cenu jednotky.
     */
    public static int costOf(UnitType type) { return type.cost; }

    /**
     * Výsledok produkcie.
     */
    public static class ProductionResult {
        /**
         * Úspech?
         */
        public final boolean success;

        /**
         * Dôvod neúspechu.
         */
        public final String failReason;

        /**
         * Vyprodukovaná jednotka.
         */
        public final AbstractUnit produced;

        private ProductionResult(boolean success, String failReason, AbstractUnit produced) {
            this.success = success;
            this.failReason = failReason;
            this.produced = produced;
        }

        /**
         * Vytvorí úspešný výsledok.
         */
        public static ProductionResult ok(AbstractUnit c) {
            return new ProductionResult(true, null, c);
        }

        /**
         * Vytvorí neúspešný výsledok.
         */
        public static ProductionResult fail(String reason) {
            return new ProductionResult(false, reason, null);
        }
    }
}
