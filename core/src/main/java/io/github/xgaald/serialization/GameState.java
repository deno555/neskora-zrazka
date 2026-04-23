package io.github.xgaald.serialization;

import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * Sériovateľný snímok minimálneho stavu hry.
 *
 * <p>Demonštruje Java serializáciu: stav možno zapísať na disk a neskôr obnoviť (save/load alebo obnova po páde).
 *
 * <p>Zachytené sú len bezpečné primitívne údaje; LibGDX objekty (Texture, Sprite …) sú vylúčené, pretože nie sú sériovateľné.
 */
public class GameState implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final Logger gameStateLog = Logger.getLogger(GameState.class.getName());

    /**
     * Odľahčený snapshot jednotky (pozícia a HP).
     */
    public static class UnitSnapshot implements Serializable {
        private static final long serialVersionUID = 1L;

        public final String type;
        public final int ownerIndex;
        public final int tileX;
        public final int tileY;
        public final int currentHp;
        public final int maxHp;

        /**
         * Vytvori novy unit snapshot
         *
         * @param type the type
         * @param ownerIndex the owner index
         * @param tileX the tile x
         * @param tileY the tile y
         * @param currentHp the current hp
         * @param maxHp the max hp
         */
        public UnitSnapshot(String type, int ownerIndex, int tileX, int tileY, int currentHp, int maxHp) {
            this.type = type;
            this.ownerIndex = ownerIndex;
            this.tileX = tileX;
            this.tileY = tileY;
            this.currentHp = currentHp;
            this.maxHp = maxHp;
        }
    }

    /**
     * Odľahčený snapshot budovy (vlastníctvo).
     */
    public static class BuildingSnapshot implements Serializable {
        private static final long serialVersionUID = 1L;

        public final int tileX;
        public final int tileY;
        public final String type;
        public final int ownerIndex;

        /**
         * Vytvorí nový Building snapshot.
         *
         * @param tileX the tile x
         * @param tileY the tile y
         * @param type the type
         * @param ownerIndex the owner index
         */
        public BuildingSnapshot(int tileX, int tileY, String type, int ownerIndex) {
            this.tileX = tileX;
            this.tileY = tileY;
            this.type = type;
            this.ownerIndex = ownerIndex;
        }
    }

    /**
     * Snapshot ekonomiky jedného hráča.
     */
    public static class PlayerSnapshot implements Serializable {
        private static final long serialVersionUID = 1L;

        public final int teamIndex;
        public final int gold;

        /**
         * Vytvori novy Player snapshot.
         *
         * @param teamIndex the team index
         * @param gold the gold
         */
        public PlayerSnapshot(int teamIndex, int gold) {
            this.teamIndex = teamIndex;
            this.gold = gold;
        }
    }

    public final int currentPlayerIndex;
    public final int turnNumber;
    public final List<UnitSnapshot> units = new ArrayList<>();
    public final List<BuildingSnapshot> buildings = new ArrayList<>();
    public final List<PlayerSnapshot> players = new ArrayList<>();

    /**
     * Vytvorí nový snapshot stavu hry.
     *
     * @param currentPlayerIndex index aktuálneho hráča
     * @param turnNumber číslo ťahu
     */
    public GameState(int currentPlayerIndex, int turnNumber) {
        this.currentPlayerIndex = currentPlayerIndex;
        this.turnNumber = turnNumber;
    }

    /**
     * Serializuje tento stav do súboru {@code file}.
     */
    public void saveTo(File file) {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(file))) {
            oos.writeObject(this);
            gameStateLog.info("Game state saved to " + file.getAbsolutePath());
        } catch (IOException e) {
            gameStateLog.warning("Failed to save game state: " + e.getMessage());
        }
    }

    /**
     * Deserializuje {@link GameState} zo súboru {@code file}, pri chybe vráti null.
     *
     * @return the game state
     */
    public static GameState loadFrom(File file) {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            GameState gs = (GameState) ois.readObject();
            gameStateLog.info("Game state loaded from " + file.getAbsolutePath());
            return gs;
        } catch (IOException | ClassNotFoundException e) {
            gameStateLog.warning("Failed to load game state: " + e.getMessage());
            return null;
        }
    }
}
