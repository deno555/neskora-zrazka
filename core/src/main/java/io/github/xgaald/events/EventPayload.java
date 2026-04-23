package io.github.xgaald.events;

import io.github.xgaald.AbstractUnit;
import io.github.xgaald.Player;
import io.github.xgaald.Building;

/**
 * Nemenný kontajner pre event data.
 * Polia môžu byť null v závislosti od typu eventu.
 */
public final class EventPayload {
    public final GameEvent event;
    public final AbstractUnit unit; // moze byt null
    public final AbstractUnit target; // moze byt null
    public final Player player; // moze byt null
    public final Building building; // moze byt null
    public final int intValue; // damage, gold,...
    public final String message;

    private EventPayload(Builder b) {
        this.event = b.event;
        this.unit = b.unit;
        this.target = b.target;
        this.player = b.player;
        this.building = b.building;
        this.intValue = b.intValue;
        this.message = b.message;
    }

    /**
     * Vytvorí nový builder pre daný event.
     *
     * @param event nenullový typ event
     * @return inštancia buildera
     */
    public static Builder of(GameEvent event) { return new Builder(event); }

    /**
     * Builder pre EventPayload s volitelnými fieldami.
     */
    public static final class Builder {
        private final GameEvent event;
        private AbstractUnit unit, target;
        private Player player;
        private Building building;
        private int intValue;
        private String message = "";

        private Builder(GameEvent event) { this.event = event; }

        /**
         * Nastavý unit.
         */
        public Builder unit(AbstractUnit u) {
            this.unit = u; return this;
        }

        /**
         * Nastavý cieľ
         */
        public Builder target(AbstractUnit t) {
            this.target = t; return this;
        }

        /**
         * Nastavie hráča.
         */
        public Builder player(Player p) {
            this.player = p; return this;
        }

        /**
         * Nastavie budovu.
         */
        public Builder building(Building b) {
            this.building = b; return this;
        }

        /**
         * Nastavie hodnoty integeru (damage, gold, etc.).
         */
        public Builder intValue(int v) {
            this.intValue = v; return this;
        }

        /**
         * Nastavie správy.
         */
        public Builder message(String m) {
            this.message = m; return this;
        }

        /**
         * Vytvára nemenný EventPayload.
         */
        public EventPayload build() {
            return new EventPayload(this);
        }
    }

    @Override
    public String toString() {
        return "EventPayload[" + event + (message.isEmpty() ? "" : ": " + message) + "]";
    }
}
