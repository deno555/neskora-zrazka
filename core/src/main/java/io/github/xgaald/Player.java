package io.github.xgaald;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import io.github.xgaald.units.HumanRange;
import io.github.xgaald.units.HumanMelee;
import io.github.xgaald.units.HeroStatue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Logger;

/**
 * Reprezentuje jedného hráča (človek alebo bot).
 */
public class Player implements Renderable {

    private static final Logger playerLog = Logger.getLogger(Player.class.getName());

    /**
     * Farby hráčov.
     */
    public static final Color[] playerColors = {
        new Color(0.5f, 0.7f, 1f, 1f),  // Modrá
        new Color(1f, 0.45f, 0.45f, 1f),  // Červená
        new Color(0.35f, 0.85f, 0.35f, 1f),  // Zelená
        new Color(1f, 0.9f, 0.2f, 1f),  // Žltá
    };

    private final int teamIndex;

    /**
     * Farba hráča.
     */
    public final Color color;

    private final List<AbstractUnit> units = new ArrayList<>();
    private int gold = 0;

    /**
     * Vytvorí hráča.
     *
     * @param teamIndex index tímu
     */
    public Player(int teamIndex) {
        this.teamIndex = teamIndex;
        this.color = (teamIndex >= 0 && teamIndex < playerColors.length) ? playerColors[teamIndex] : new Color(MathUtils.random(), MathUtils.random(), MathUtils.random(), 1f);
    }

    /**
     * Pridá lukostrelca.
     */
    public HumanRange addRanged(float tileSizeScale) {
        HumanRange c = new HumanRange(color, tileSizeScale);
        units.add(c);
        playerLog.fine("Player " + teamIndex + " added HumanRange");
        return c;
    }

    /**
     * Pridá bojovníka.
     */
    public HumanMelee addMelee(float tileSizeScale) {
        HumanMelee c = new HumanMelee(color, tileSizeScale);
        units.add(c);
        playerLog.fine("Player " + teamIndex + " added HumanMelee");
        return c;
    }

    /**
     * Pridá hrdinskú sochu.
     */
    public HeroStatue addStatue(float tileSizeScale) {
        HeroStatue s = new HeroStatue(color, tileSizeScale);
        units.add(s);
        playerLog.fine("Player " + teamIndex + " added HeroStatue");
        return s;
    }

    /**
     * Vráti zoznam jednotiek.
     */
    public List<AbstractUnit> getUnits() { return units; }

    /**
     * Vráti nemodifikovateľný zoznam jednotiek.
     */
    public List<AbstractUnit> getUnitsView() { return Collections.unmodifiableList(units); }

    /**
     * Vlastní hráč jednotku?
     */
    public boolean ownsUnit(AbstractUnit u) { return units.contains(u); }

    /** Vykreslí všetky jednotky hráča. */
    @Override
    public void draw(SpriteBatch batch) {
        units.forEach(u -> u.draw(batch));
    }

    /**
     * Pridá zlato hráčovi.
     */
    public void addGold(int amount) {
        gold += amount;
        playerLog.fine("Player " + teamIndex + " gold: " + gold + " (+" + amount + ")");
    }

    /**
     * Vráti množstvo zlata.
     */
    public int getGold() {
        return gold;
    }

    /**
     * Vráti index tímu.
     */
    public int getTeamIndex() {
        return teamIndex;
    }

    /**
     * Vráti farbu hráča.
     */
    public Color getColor() {
        return color;
    }

    /**
     * Je hráč eliminovaný?
     */
    public boolean isEliminated() {
        return units.isEmpty();
    }
}
