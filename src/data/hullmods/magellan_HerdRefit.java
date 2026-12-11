package data.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import data.hullmods.MagellanBlockedHullmodDisplayScript;
import data.hullmods.magellan_hullmodUtils;
import java.awt.Color;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class magellan_HerdRefit
extends BaseHullMod {
    private static final String INTERVAL_KEY = "magellan_herdrefit_interval";
    private static final Set<String> BLOCKED_HULLMODS = new HashSet<String>(3);
    private final String DEMIL = "magellan_engineering_civ";
    private static Map speed = new HashMap();
    private static Map accmult = new HashMap();
    public static final float HEALTH_BONUS = 50.0f;
    public static final float ARMOR_BONUS = 5.0f;
    public static final float TURN_PENALTY = 15.0f;
    public static final float ENGINE_DAMAGE_MULT = 1.5f;
    public static float DMOD_AVOID_CHANCE;
    public static final float SPEED_PENALTY_PERCENT = 0.0f;
    
    public static final float FLAMEOUT_CHANCE_SO = 0.01f;
    private Color color = new Color(175, 225, 175, 200);

    public int getDisplaySortOrder() {
        return 0;
    }

    public int getDisplayCategoryIndex() {
        return 0;
    }

    private String getString(String key) {
        return Global.getSettings().getString("Hullmod", "magellan_" + key);
    }

    public void applyEffectsBeforeShipCreation(ShipAPI.HullSize hullSize, MutableShipStatsAPI stats, String id) {
        if (stats == null) return;
        stats.getWeaponHealthBonus().modifyPercent(id, HEALTH_BONUS);
        stats.getArmorBonus().modifyPercent(id, ARMOR_BONUS);
        stats.getWeaponTurnRateBonus().modifyMult(id, 1.0f - TURN_PENALTY * 0.01f);
        stats.getDynamic().getMod("dmod_acquire_prob_mod").modifyMult(id, 1.0f - DMOD_AVOID_CHANCE * 0.01f);
        Float spd = hullSize != null ? (Float) speed.get(hullSize) : null;
        if (spd != null) {
            stats.getMaxSpeed().modifyFlat(id, spd.floatValue());
        }
        Float acc = hullSize != null ? (Float) accmult.get(hullSize) : null;
        if (acc != null) {
            stats.getAcceleration().modifyMult(id, 1.0f + acc.floatValue() / 2.0f);
            stats.getDeceleration().modifyMult(id, acc.floatValue());
        }
        stats.getEngineDamageTakenMult().modifyMult(id, ENGINE_DAMAGE_MULT);
        if (stats.getVariant() != null && (stats.getVariant().hasHullMod("safetyoverrides") || stats.getVariant().hasHullMod("eis_aquila"))) {
            stats.getEngineMalfunctionChance().modifyFlat(id, 0.01f);
        }
    }

    public void advanceInCombat(ShipAPI ship, float amount) {
        if (ship == null || ship.getEngineController() == null || !ship.isAlive()) return;
        if (Global.getCombatEngine() != null && Global.getCombatEngine().isPaused()) return;
        IntervalUtil shipInterval = null;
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
            float enginejitter = 0.1f + 0.1f * (float)Math.random();
            ship.getEngineController().fadeToOtherColor(this, this.color, (Color)null, 1.0f, enginejitter);
            ship.getEngineController().extendFlame(this, 0.0f, enginejitter, enginejitter);
        }
    }

    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        float pad = 10.0f;
        float pad2S = 4.0f;
        float padS = 2.0f;
        Color h = Misc.getHighlightColor();
        Color bad = Misc.getNegativeHighlightColor();
        Color badbg = magellan_hullmodUtils.getNegativeBGColor();
        Color herd = magellan_hullmodUtils.getHerdHLColor();
        Color herdbg = magellan_hullmodUtils.getHerdBGColor();
        tooltip.addSectionHeading(this.getString("EngTitle"), herd, herdbg, Alignment.MID, 10.0f);
        tooltip.addPara("- " + this.getString("EngDesc1"), 10.0f, h, new String[]{"50%"});
        tooltip.addPara("- " + this.getString("EngDesc2"), 2.0f, h, new String[]{"15%"});
        tooltip.addPara("- " + this.getString("EngDesc4"), 2.0f, h, new String[]{"20%"});
        LabelAPI label = tooltip.addPara("\u2014\u2014\u2014 " + this.getString("HerdRefitTitle") + " \u2014\u2014\u2014", herd, 4.0f);
        label.setAlignment(Alignment.MID);
        tooltip.addPara("- Base armor increased by %s.", 2.0f, h, new String[]{"5%"});
        tooltip.addPara("- " + this.getString("HerdRefitDesc3"), 4.0f, h, new String[]{"20", "15", "10", "5"});
        tooltip.addPara("- Acceleration increased by %s/%s/%s/%s, while deceleration is reduced by %s/%s/%s/%s, by hull size.", 2.0f, h, new String[]{"30%", "25%", "20%", "15%", "40%", "50%", "60%", "70%"});
        tooltip.addPara("- " + this.getString("HerdRefitDesc5"), 2.0f, h, new String[]{"50%"});
        tooltip.addPara("- Installing %s introduces a %s chance of engine malfunctions in combat.", 2.0f, bad, new String[]{"Safety Overrides", "1%"});
        tooltip.addSectionHeading(this.getString("IncompTitle"), bad, badbg, Alignment.MID, 10.0f);
        TooltipMakerAPI text = tooltip.beginImageWithText("graphics/Magellan/icons/tooltip/hullmod_incompatible.png", 40.0f);
        text.addPara(this.getString("AllIncomp"), 2.0f);
        text.addPara("- Hardened Shields", bad, 2.0f);
        text.addPara("- Armored Weapon Mounts", bad, 0.0f);
                tooltip.addImageWithText(10.0f);
    }

    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        if (ship == null || ship.getVariant() == null) return;
        for (String tmp : BLOCKED_HULLMODS) {
            if (!ship.getVariant().getHullMods().contains(tmp)) continue;
            ship.getVariant().removeMod(tmp);
            MagellanBlockedHullmodDisplayScript.showBlocked(ship);
        }
        if (ship.getVariant().getHullMods().contains("magellan_engineering_civ")) {
            ship.getVariant().removeMod("magellan_engineering_civ");
        }
    }

    static {
        speed.put(ShipAPI.HullSize.DEFAULT, 0.0f);
        speed.put(ShipAPI.HullSize.FIGHTER, 0.0f);
        speed.put(ShipAPI.HullSize.FRIGATE, Float.valueOf(20.0f));
        speed.put(ShipAPI.HullSize.DESTROYER, Float.valueOf(15.0f));
        speed.put(ShipAPI.HullSize.CRUISER, Float.valueOf(10.0f));
        speed.put(ShipAPI.HullSize.CAPITAL_SHIP, Float.valueOf(5.0f));
        accmult.put(ShipAPI.HullSize.DEFAULT, 1.0f);
        accmult.put(ShipAPI.HullSize.FIGHTER, 1.0f);
        accmult.put(ShipAPI.HullSize.FRIGATE, Float.valueOf(0.6f));
        accmult.put(ShipAPI.HullSize.DESTROYER, Float.valueOf(0.5f));
        accmult.put(ShipAPI.HullSize.CRUISER, Float.valueOf(0.4f));
        accmult.put(ShipAPI.HullSize.CAPITAL_SHIP, Float.valueOf(0.3f));
        DMOD_AVOID_CHANCE = 20.0f;
        BLOCKED_HULLMODS.add("hardenedshieldemitter");
        BLOCKED_HULLMODS.add("armoredweapons");
            }
}

