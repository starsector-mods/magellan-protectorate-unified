package data.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import java.awt.Color;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class magellan_HerdRefit extends BaseHullMod {
    private static final String INTERVAL_KEY = "magellan_herdrefit_interval";
    private static final Set<String> BLOCKED_HULLMODS = new HashSet<>(2);
    private static final String DEMIL = "magellan_engineering_civ";

    // 2 Bonuses (Unique scrap-pirate profile — does NOT inherit military baseline)
    private static final Map<ShipAPI.HullSize, Float> SPEED = new EnumMap<>(ShipAPI.HullSize.class);
    private static final Map<ShipAPI.HullSize, Float> ACCEL_BONUS = new EnumMap<>(ShipAPI.HullSize.class);
    public static final float HULL_BONUS = 8.0f;

    // 3 Tradeoffs
    private static final Map<ShipAPI.HullSize, Float> DECEL_MULT = new EnumMap<>(ShipAPI.HullSize.class);
    public static final float ENGINE_DAMAGE_MULT = 1.45f;
    public static final float TURN_PENALTY = 15.0f;
    public static final float FLAMEOUT_CHANCE_SO = 0.01f;

    private final Color color = new Color(175, 225, 175, 200);

    static {
        SPEED.put(ShipAPI.HullSize.DEFAULT, 0.0f);
        SPEED.put(ShipAPI.HullSize.FIGHTER, 0.0f);
        SPEED.put(ShipAPI.HullSize.FRIGATE, 18.0f);
        SPEED.put(ShipAPI.HullSize.DESTROYER, 14.0f);
        SPEED.put(ShipAPI.HullSize.CRUISER, 9.0f);
        SPEED.put(ShipAPI.HullSize.CAPITAL_SHIP, 5.0f);

        ACCEL_BONUS.put(ShipAPI.HullSize.DEFAULT, 0.0f);
        ACCEL_BONUS.put(ShipAPI.HullSize.FIGHTER, 0.0f);
        ACCEL_BONUS.put(ShipAPI.HullSize.FRIGATE, 25.0f);
        ACCEL_BONUS.put(ShipAPI.HullSize.DESTROYER, 20.0f);
        ACCEL_BONUS.put(ShipAPI.HullSize.CRUISER, 15.0f);
        ACCEL_BONUS.put(ShipAPI.HullSize.CAPITAL_SHIP, 10.0f);

        DECEL_MULT.put(ShipAPI.HullSize.DEFAULT, 1.0f);
        DECEL_MULT.put(ShipAPI.HullSize.FIGHTER, 1.0f);
        DECEL_MULT.put(ShipAPI.HullSize.FRIGATE, 0.70f);
        DECEL_MULT.put(ShipAPI.HullSize.DESTROYER, 0.65f);
        DECEL_MULT.put(ShipAPI.HullSize.CRUISER, 0.60f);
        DECEL_MULT.put(ShipAPI.HullSize.CAPITAL_SHIP, 0.55f);

        BLOCKED_HULLMODS.add("hardenedshieldemitter");
        BLOCKED_HULLMODS.add("armoredweapons");
    }

    @Override
    public int getDisplaySortOrder() {
        return 0;
    }

    @Override
    public int getDisplayCategoryIndex() {
        return 0;
    }

    private String getString(String key) {
        return Global.getSettings().getString("Hullmod", "magellan_" + key);
    }

    @Override
    public void applyEffectsBeforeShipCreation(ShipAPI.HullSize hullSize, MutableShipStatsAPI stats, String id) {
        if (stats == null) return;

        // 2 Bonuses
        Float spd = hullSize != null ? SPEED.get(hullSize) : null;
        if (spd != null && spd > 0.0f && stats.getMaxSpeed() != null) {
            stats.getMaxSpeed().modifyFlat(id, spd);
        }
        Float acc = hullSize != null ? ACCEL_BONUS.get(hullSize) : null;
        if (acc != null && acc > 0.0f && stats.getAcceleration() != null) {
            stats.getAcceleration().modifyPercent(id, acc);
        }
        if (stats.getHullBonus() != null) {
            stats.getHullBonus().modifyPercent(id, HULL_BONUS);
        }

        // 3 Tradeoffs
        Float decel = hullSize != null ? DECEL_MULT.get(hullSize) : null;
        if (decel != null && stats.getDeceleration() != null) {
            stats.getDeceleration().modifyMult(id, decel);
        }
        if (stats.getEngineDamageTakenMult() != null) {
            stats.getEngineDamageTakenMult().modifyMult(id, ENGINE_DAMAGE_MULT);
        }
        if (stats.getWeaponTurnRateBonus() != null) {
            stats.getWeaponTurnRateBonus().modifyMult(id, 1.0f - TURN_PENALTY * 0.01f);
        }
        if (stats.getVariant() != null && (stats.getVariant().hasHullMod("safetyoverrides") || stats.getVariant().hasHullMod("eis_aquila"))) {
            stats.getEngineMalfunctionChance().modifyFlat(id, FLAMEOUT_CHANCE_SO);
        }
    }

    @Override
    public void advanceInCombat(ShipAPI ship, float amount) {
        if (ship == null || ship.getEngineController() == null || !ship.isAlive()) return;
        if (Global.getCombatEngine() != null && Global.getCombatEngine().isPaused()) return;
        IntervalUtil shipInterval;
        if (ship.getCustomData() != null) {
            Object existing = ship.getCustomData().get(INTERVAL_KEY);
            if (existing instanceof IntervalUtil) {
                shipInterval = (IntervalUtil) existing;
            } else {
                shipInterval = new IntervalUtil(0.12f, 0.2f);
                ship.setCustomData(INTERVAL_KEY, shipInterval);
            }
        } else {
            shipInterval = new IntervalUtil(0.12f, 0.2f);
        }
        shipInterval.advance(amount);
        if (shipInterval.intervalElapsed()) {
            float enginejitter = 0.1f + 0.1f * (float) Math.random();
            ship.getEngineController().fadeToOtherColor(this, this.color, null, 1.0f, enginejitter);
            ship.getEngineController().extendFlame(this, 0.0f, enginejitter, enginejitter);
        }
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        Color pos = Misc.getPositiveHighlightColor();
        Color bad = Misc.getNegativeHighlightColor();
        Color herd = magellan_hullmodUtils.getHerdHLColor();
        Color herdbg = magellan_hullmodUtils.getHerdBGColor();

        tooltip.addSectionHeading(getString("HerdRefitTitle"), herd, herdbg, Alignment.MID, 10.0f);
        tooltip.addPara("- " + getString("HerdRefitDesc3"), 10.0f, pos, "18", "14", "9", "5");
        tooltip.addPara("- Acceleration increased by %s/%s/%s/%s, by hull size.", 2.0f, pos, "25%", "20%", "15%", "10%");
        tooltip.addPara("- Base hull integrity increased by %s.", 2.0f, pos, Math.round(HULL_BONUS) + "%");
        tooltip.addPara("- Deceleration reduced by %s/%s/%s/%s, by hull size.", 2.0f, bad, "30%", "35%", "40%", "45%");
        tooltip.addPara("- " + getString("HerdRefitDesc5"), 2.0f, bad, Math.round((ENGINE_DAMAGE_MULT - 1.0f) * 100.0f) + "%");
        tooltip.addPara("- " + getString("EngDesc2"), 2.0f, bad, Math.round(TURN_PENALTY) + "%");
        tooltip.addPara("- Installing %s introduces a %s chance of engine malfunctions in combat.", 2.0f, bad, "Safety Overrides", "1%");

        magellan_Engineering.addBaseIncompatTooltip(tooltip);
    }

    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        if (ship == null || ship.getVariant() == null) return;
        for (String tmp : BLOCKED_HULLMODS) {
            if (!ship.getVariant().getHullMods().contains(tmp)) continue;
            ship.getVariant().removeMod(tmp);
            MagellanBlockedHullmodDisplayScript.showBlocked(ship);
        }
        if (ship.getVariant().getHullMods().contains(DEMIL)) {
            ship.getVariant().removeMod(DEMIL);
        }
    }
}
