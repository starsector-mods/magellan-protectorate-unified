package data.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;

import java.awt.Color;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class magellan_Movement extends BaseHullMod {

    public static final String HULLMOD_ID = "magellan_movement_mod";
    public static final String EXCLUSIVE_CATEGORY = "magellan_exclusive_hullmod";

    // 2 Bonuses (top speed by hull size + rotational torque, with marginal S-Mod increase)
    public static final float TURN_TORQUE_BONUS = 35.0f;        // +35% ship turn rate & turn acceleration
    public static final float SMOD_TURN_TORQUE_BONUS = 42.0f;   // +42% ship turn rate & turn acceleration

    // 3 Maluses (partially mitigated by S-Mod)
    public static final float PEAK_CR_MULT = 0.88f;             // -12% peak performance time
    public static final float SMOD_PEAK_CR_MULT = 0.92f;        // -8% peak performance time
    public static final float CR_LOSS_PERCENT = 15.0f;          // +15% CR degradation rate
    public static final float SMOD_CR_LOSS_PERCENT = 10.0f;     // +10% CR degradation rate
    public static final float ENGINE_DAMAGE_MULT = 1.30f;       // +30% engine damage taken
    public static final float SMOD_ENGINE_DAMAGE_MULT = 1.18f;  // +18% engine damage taken

    private static final Map<ShipAPI.HullSize, Float> baseSpeed = new EnumMap<>(ShipAPI.HullSize.class);
    private static final Map<ShipAPI.HullSize, Float> smodSpeed = new EnumMap<>(ShipAPI.HullSize.class);
    private static final Set<String> COMPATIBLE_HULLMODS;

    static {
        baseSpeed.put(ShipAPI.HullSize.DEFAULT, 0.0f);
        baseSpeed.put(ShipAPI.HullSize.FIGHTER, 0.0f);
        baseSpeed.put(ShipAPI.HullSize.FRIGATE, 15.0f);
        baseSpeed.put(ShipAPI.HullSize.DESTROYER, 12.0f);
        baseSpeed.put(ShipAPI.HullSize.CRUISER, 10.0f);
        baseSpeed.put(ShipAPI.HullSize.CAPITAL_SHIP, 6.0f);

        smodSpeed.put(ShipAPI.HullSize.DEFAULT, 0.0f);
        smodSpeed.put(ShipAPI.HullSize.FIGHTER, 0.0f);
        smodSpeed.put(ShipAPI.HullSize.FRIGATE, 18.0f);
        smodSpeed.put(ShipAPI.HullSize.DESTROYER, 14.0f);
        smodSpeed.put(ShipAPI.HullSize.CRUISER, 12.0f);
        smodSpeed.put(ShipAPI.HullSize.CAPITAL_SHIP, 8.0f);

        Set<String> set = new HashSet<>();
        set.add("magellan_engineering");
        set.add("magellan_noshield");
        set.add("magellan_engineering_civ");
        set.add("magellan_classicdesign_b");
        set.add("magellan_classicdesign");
        set.add("magellan_blackcollarmod");
        set.add("magellan_startigermod");
        set.add("magellan_levellermod");
        set.add("magellan_herdmod");
        set.add("magellan_autodef");
        set.add("magellan_yellowtailmod");
        set.add("magellan_smugglerMod");
        set.add("magellan_marauderMod");
        set.add("magellan_mothershipcore");
        set.add("magellan_duncanMod");
        COMPATIBLE_HULLMODS = Collections.unmodifiableSet(set);
    }

    @Override
    public int getDisplaySortOrder() {
        return 4;
    }

    @Override
    public int getDisplayCategoryIndex() {
        return 3;
    }

    @Override
    public boolean isSMod(MutableShipStatsAPI stats) {
        if (super.isSMod(stats)) return true;
        if (stats != null && stats.getVariant() != null) {
            com.fs.starfarer.api.combat.ShipVariantAPI v = stats.getVariant();
            return (v.getSMods() != null && v.getSMods().contains(HULLMOD_ID))
                || (v.getSModdedBuiltIns() != null && v.getSModdedBuiltIns().contains(HULLMOD_ID));
        }
        return false;
    }

    @Override
    public void applyEffectsBeforeShipCreation(ShipAPI.HullSize hullSize, MutableShipStatsAPI stats, String id) {
        if (stats == null) return;

        boolean isSMod = isSMod(stats);
        Map<ShipAPI.HullSize, Float> spdMap = isSMod ? smodSpeed : baseSpeed;
        Float spd = hullSize != null ? spdMap.get(hullSize) : 0f;
        float totalSpeed = spd != null ? spd : 0f;

        if (totalSpeed > 0f && stats.getMaxSpeed() != null) {
            stats.getMaxSpeed().modifyFlat(id, totalSpeed);
        }

        float torqueBonus = isSMod ? SMOD_TURN_TORQUE_BONUS : TURN_TORQUE_BONUS;
        if (stats.getMaxTurnRate() != null) {
            stats.getMaxTurnRate().modifyPercent(id, torqueBonus);
        }
        if (stats.getTurnAcceleration() != null) {
            stats.getTurnAcceleration().modifyPercent(id, torqueBonus);
        }

        float peakMult = isSMod ? SMOD_PEAK_CR_MULT : PEAK_CR_MULT;
        float crLoss = isSMod ? SMOD_CR_LOSS_PERCENT : CR_LOSS_PERCENT;
        float engDamageMult = isSMod ? SMOD_ENGINE_DAMAGE_MULT : ENGINE_DAMAGE_MULT;

        if (stats.getPeakCRDuration() != null) {
            stats.getPeakCRDuration().modifyMult(id, peakMult);
        }
        if (stats.getCRLossPerSecondPercent() != null) {
            stats.getCRLossPerSecondPercent().modifyPercent(id, crLoss);
        }
        if (stats.getEngineDamageTakenMult() != null) {
            stats.getEngineDamageTakenMult().modifyMult(id, engDamageMult);
        }
    }

    @Override
    public void advanceInCombat(ShipAPI ship, float amount) {
        if (ship == null || ship.getEngineController() == null || !ship.isAlive() || ship.isHulk()) return;
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine != null && engine.isPaused()) return;

        float enginejitter = 0.15f + 0.05f * (float) Math.random();
        Color flameColor = new Color(180, 220, 255, 255);

        if (ship.getEngineController().isTurningLeft() || ship.getEngineController().isTurningRight() || ship.getEngineController().isDecelerating()) {
            ship.getEngineController().fadeToOtherColor(this, flameColor, null, 1.0f, enginejitter * 1.5f);
            ship.getEngineController().extendFlame(this, 0.15f, enginejitter, enginejitter);
        }
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        if (tooltip == null) return;

        float pad = 10.0f;
        float padS = 2.0f;
        Color pos = Misc.getPositiveHighlightColor();
        Color bad = Misc.getNegativeHighlightColor();
        Color story = Misc.getStoryOptionColor();
        Color mag = magellan_hullmodUtils.getMagellanHLColor();
        Color magbg = magellan_hullmodUtils.getMagellanBGColor();
        Color quote = magellan_hullmodUtils.getQuoteColor();
        Color attrib = Misc.getGrayColor();

        tooltip.addSectionHeading("Magellan High-Torque Grid", mag, magbg, Alignment.MID, pad);

        boolean isSMod = false;
        if (ship != null && ship.getMutableStats() != null) {
            isSMod = isSMod(ship.getMutableStats());
        }

        TooltipMakerAPI text = tooltip.beginImageWithText("graphics/Magellan/icons/tooltip/magellan_hullmod_movement.png", 40.0f);
        if (text == null) text = tooltip;

        float torqueBonus = isSMod ? SMOD_TURN_TORQUE_BONUS : TURN_TORQUE_BONUS;
        float peakPen = (1f - (isSMod ? SMOD_PEAK_CR_MULT : PEAK_CR_MULT)) * 100f;
        float crLoss = isSMod ? SMOD_CR_LOSS_PERCENT : CR_LOSS_PERCENT;
        float engPen = ((isSMod ? SMOD_ENGINE_DAMAGE_MULT : ENGINE_DAMAGE_MULT) - 1f) * 100f;

        Map<ShipAPI.HullSize, Float> spdMap = isSMod ? smodSpeed : baseSpeed;
        if (ship != null && ship.getHullSize() != null && spdMap.containsKey(ship.getHullSize()) && spdMap.get(ship.getHullSize()) > 0f) {
            float spd = spdMap.get(ship.getHullSize());
            text.addPara("• Increases combat top speed by %s for this %s.", padS, pos, "+" + Math.round(spd) + " su", ship.getHullSize().name().toLowerCase().replace('_', ' '));
        } else if (isSMod) {
            text.addPara("• Increases combat top speed by %s / %s / %s / %s (Frigate / Destroyer / Cruiser / Capital).", padS, pos, "+18 su", "+14 su", "+12 su", "+8 su");
        } else {
            text.addPara("• Increases combat top speed by %s / %s / %s / %s (Frigate / Destroyer / Cruiser / Capital).", padS, pos, "+15 su", "+12 su", "+10 su", "+6 su");
        }
        text.addPara("• Improves ship turn rate and turn acceleration by %s.", padS, pos, "+" + Math.round(torqueBonus) + "%");
        text.addPara("• Reduces peak performance time by %s due to heavy hydraulic servo wear.", padS, bad, "-" + Math.round(peakPen) + "%");
        text.addPara("• Increases rate of CR degradation by %s after peak performance expires.", padS, bad, "+" + Math.round(crLoss) + "%");
        text.addPara("• Increases engine damage taken in combat by %s due to exposed vernier manifolds.", padS, bad, "+" + Math.round(engPen) + "%");

        if (text != tooltip) {
            tooltip.addImageWithText(pad);
        }

        tooltip.addSectionHeading(isSMod ? "S-Mod Upgrade Active" : "S-Mod Bonus", story, magbg, Alignment.MID, pad);
        tooltip.addPara("• Marginally increases combat top speed bonus to %s and turn rate/acceleration bonus to %s.",
                padS, story, "+18/+14/+12/+8 su", "+" + Math.round(SMOD_TURN_TORQUE_BONUS) + "%");
        tooltip.addPara("• Mitigates peak performance penalty to %s, CR degradation penalty to %s, and engine damage penalty to %s.",
                padS, story,
                "-" + Math.round((1f - SMOD_PEAK_CR_MULT) * 100f) + "%",
                "+" + Math.round(SMOD_CR_LOSS_PERCENT) + "%",
                "+" + Math.round((SMOD_ENGINE_DAMAGE_MULT - 1f) * 100f) + "%");

        tooltip.addPara("Proprietary Magellan Hullmod: Can only be installed on Magellan Protectorate hulls. Mutually exclusive with other Magellan doctrine hullmods.", Misc.getGrayColor(), pad);

        LabelAPI label = tooltip.addPara("\"Fire without maneuver is a waste of ammunition. Maneuver without fire is begging for someone to call in artillery on your last known position.\"", quote, pad);
        if (label != null) {
            label.italicize(0.12f);
        }
        tooltip.addPara("      — Blackcollar aphorism", attrib, padS);
    }

    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if (index == 0) {
            if (hullSize != null && baseSpeed.containsKey(hullSize) && baseSpeed.get(hullSize) > 0f) {
                return "+" + baseSpeed.get(hullSize).intValue() + " su";
            }
            return "+15/+12/+10/+6 su";
        }
        if (index == 1) return "" + Math.round(TURN_TORQUE_BONUS) + "%";
        if (index == 2) return "" + Math.round((1f - PEAK_CR_MULT) * 100f) + "%";
        if (index == 3) return "" + Math.round(CR_LOSS_PERCENT) + "%";
        if (index == 4) return "" + Math.round((ENGINE_DAMAGE_MULT - 1f) * 100f) + "%";
        return null;
    }

    @Override
    public boolean hasSModEffect() {
        return true;
    }

    @Override
    public String getSModDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if (index == 0) {
            if (hullSize != null && smodSpeed.containsKey(hullSize) && smodSpeed.get(hullSize) > 0f) {
                return "+" + smodSpeed.get(hullSize).intValue() + " su";
            }
            return "+18/+14/+12/+8 su";
        }
        if (index == 1) return "+" + Math.round(SMOD_TURN_TORQUE_BONUS) + "%";
        if (index == 2) return "-" + Math.round((1f - SMOD_PEAK_CR_MULT) * 100f) + "%";
        if (index == 3) return "+" + Math.round(SMOD_CR_LOSS_PERCENT) + "%";
        if (index == 4) return "+" + Math.round((SMOD_ENGINE_DAMAGE_MULT - 1f) * 100f) + "%";
        return null;
    }

    @Override
    public boolean showInRefitScreenModPickerFor(ShipAPI ship) {
        return true;
    }

    @Override
    public boolean isApplicableToShip(ShipAPI ship) {
        if (ship == null || ship.getVariant() == null) return false;
        if (shipHasOtherModInCategory(ship, HULLMOD_ID, EXCLUSIVE_CATEGORY)) {
            return false;
        }
        return hasCompatibleMagellanHull(ship) && super.isApplicableToShip(ship);
    }

    @Override
    public String getUnapplicableReason(ShipAPI ship) {
        if (ship == null || ship.getVariant() == null) return "Cannot be installed";
        if (shipHasOtherModInCategory(ship, HULLMOD_ID, EXCLUSIVE_CATEGORY)) {
            return "Can only install one proprietary Magellan hullmod at a time";
        }
        if (!hasCompatibleMagellanHull(ship)) {
            return "Must be installed on a Magellan Protectorate vessel";
        }
        return super.getUnapplicableReason(ship);
    }

    private boolean hasCompatibleMagellanHull(ShipAPI ship) {
        if (ship == null || ship.getVariant() == null) return false;
        for (String hullmod : COMPATIBLE_HULLMODS) {
            if (ship.getVariant().hasHullMod(hullmod)) return true;
        }
        return false;
    }
}
