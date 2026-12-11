package data.hullmods.magellan;

import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.WeaponRangeModifier;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import data.hullmods.magellan_hullmodUtils;

import java.awt.Color;

public class TrajectoryAnalyzer extends BaseHullMod {

    public static final float RANGE_BONUS_COMPOSITE = 20f;
    public static final float SMOD_RANGE_BONUS_COMPOSITE = 25f;
    public static final float RANGE_BONUS_MISSILE = 10f;
    public static final float SMOD_RANGE_BONUS_MISSILE = 12f;

    public static final float WEAPON_TURN_RATE_PENALTY = -20f;
    public static final float SMOD_WEAPON_TURN_RATE_PENALTY = -12f;
    public static final float RECOIL_MULT = 1.20f;
    public static final float SMOD_RECOIL_MULT = 1.12f;
    public static final float MISSILE_ROF_MULT = 0.85f;
    public static final float SMOD_MISSILE_ROF_MULT = 0.90f;

    private static final String THIS_MOD = "magellan_trajectory_analyzer";
    private static final String CONFLICT_MOD = "tw_modernized_rangefinder";
    private static final String CONFLICT_MOD_2 = "vice_adaptive_trajectory_analyzer";
    private static final String ARCHAIC = "archaic_c";

    @Override
    public boolean isSMod(MutableShipStatsAPI stats) {
        if (super.isSMod(stats)) return true;
        if (stats != null && stats.getVariant() != null) {
            com.fs.starfarer.api.combat.ShipVariantAPI v = stats.getVariant();
            return (v.getSMods() != null && v.getSMods().contains(THIS_MOD))
                || (v.getSModdedBuiltIns() != null && v.getSModdedBuiltIns().contains(THIS_MOD));
        }
        return false;
    }

    @Override
    public void applyEffectsBeforeShipCreation(HullSize hullSize, MutableShipStatsAPI stats, String id) {
        if (stats == null) return;

        boolean isSMod = isSMod(stats);
        float missileRange = isSMod ? SMOD_RANGE_BONUS_MISSILE : RANGE_BONUS_MISSILE;
        float turnPenalty = isSMod ? SMOD_WEAPON_TURN_RATE_PENALTY : WEAPON_TURN_RATE_PENALTY;
        float recoilMult = isSMod ? SMOD_RECOIL_MULT : RECOIL_MULT;
        float missileRofMult = isSMod ? SMOD_MISSILE_ROF_MULT : MISSILE_ROF_MULT;

        if (stats.getMissileWeaponRangeBonus() != null) {
            stats.getMissileWeaponRangeBonus().modifyPercent(id, missileRange);
        }
        if (stats.getWeaponTurnRateBonus() != null) {
            stats.getWeaponTurnRateBonus().modifyPercent(id, turnPenalty);
        }
        if (stats.getMaxRecoilMult() != null) {
            stats.getMaxRecoilMult().modifyMult(id, recoilMult);
        }
        if (stats.getRecoilPerShotMult() != null) {
            stats.getRecoilPerShotMult().modifyMult(id, recoilMult);
        }
        if (stats.getMissileRoFMult() != null) {
            stats.getMissileRoFMult().modifyMult(id, missileRofMult);
        }
    }

    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        if (ship == null || ship.getVariant() == null) return;
        if (!ship.hasListenerOfClass(CompositeMagellanRangeModifier.class)) {
            ship.addListener(new CompositeMagellanRangeModifier());
        }
    }

    public static class CompositeMagellanRangeModifier implements WeaponRangeModifier {
        public CompositeMagellanRangeModifier() {}

        @Override
        public float getWeaponRangePercentMod(ShipAPI ship, WeaponAPI weapon) {
            if (ship == null || weapon == null || weapon.getSpec() == null || !weapon.getSpec().hasTag(ARCHAIC)) return 0f;
            float bonus = RANGE_BONUS_COMPOSITE;
            if (ship.getVariant() != null) {
                boolean isSMod = (ship.getVariant().getSMods() != null && ship.getVariant().getSMods().contains(THIS_MOD))
                        || (ship.getVariant().getSModdedBuiltIns() != null && ship.getVariant().getSModdedBuiltIns().contains(THIS_MOD));
                if (isSMod) {
                    bonus = SMOD_RANGE_BONUS_COMPOSITE;
                }
            }
            return bonus;
        }

        @Override
        public float getWeaponRangeFlatMod(ShipAPI ship, WeaponAPI weapon) {
            return 0f;
        }

        @Override
        public float getWeaponRangeMultMod(ShipAPI ship, WeaponAPI weapon) {
            return 1f;
        }
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        if (tooltip == null) return;

        float pad = 10.0f;
        float padS = 2.0f;
        Color pos = Misc.getPositiveHighlightColor();
        Color bad = Misc.getNegativeHighlightColor();
        Color story = Misc.getStoryOptionColor();
        Color mag = magellan_hullmodUtils.getMagellanHLColor();
        Color magbg = magellan_hullmodUtils.getMagellanBGColor();

        tooltip.addSectionHeading("Magellan Trajectory Analyzer", mag, magbg, Alignment.MID, pad);

        boolean isSMod = false;
        if (ship != null && ship.getMutableStats() != null) {
            isSMod = isSMod(ship.getMutableStats());
        }

        TooltipMakerAPI text = tooltip.beginImageWithText("graphics/Magellan/hullmods/magellan_trajectory_analyzer.png", 40.0f);
        if (text == null) text = tooltip;

        float compBonus = isSMod ? SMOD_RANGE_BONUS_COMPOSITE : RANGE_BONUS_COMPOSITE;
        float misBonus = isSMod ? SMOD_RANGE_BONUS_MISSILE : RANGE_BONUS_MISSILE;
        float turnPen = isSMod ? SMOD_WEAPON_TURN_RATE_PENALTY : WEAPON_TURN_RATE_PENALTY;
        float recoilPen = ((isSMod ? SMOD_RECOIL_MULT : RECOIL_MULT) - 1f) * 100f;
        float rofPen = (1f - (isSMod ? SMOD_MISSILE_ROF_MULT : MISSILE_ROF_MULT)) * 100f;

        text.addPara("• Increases the weapon range of %s weapons by %s.", padS, pos, "Archaic Composite (archaic_c)", "+" + Math.round(compBonus) + "%");
        text.addPara("• Increases the range of conventional %s weapons by %s.", padS, pos, "missile", "+" + Math.round(misBonus) + "%");
        text.addPara("• Reduces weapon and turret traversal speed by %s.", padS, bad, "" + Math.round(turnPen) + "%");
        text.addPara("• Increases maximum weapon recoil and recoil per shot by %s.", padS, bad, "+" + Math.round(recoilPen) + "%");
        text.addPara("• Reduces missile weapon rate of fire by %s due to pre-launch telemetry syncing.", padS, bad, "-" + Math.round(rofPen) + "%");

        if (text != tooltip) {
            tooltip.addImageWithText(pad);
        }

        tooltip.addSectionHeading(isSMod ? "S-Mod Upgrade Active" : "S-Mod Bonus", story, magbg, Alignment.MID, pad);
        tooltip.addPara("• Marginally increases Archaic Composite range bonus to %s and missile range bonus to %s.",
                padS, story, "+" + Math.round(SMOD_RANGE_BONUS_COMPOSITE) + "%", "+" + Math.round(SMOD_RANGE_BONUS_MISSILE) + "%");
        tooltip.addPara("• Mitigates turret traversal penalty to %s, recoil penalty to %s, and missile RoF penalty to %s.",
                padS, story,
                "" + Math.round(SMOD_WEAPON_TURN_RATE_PENALTY) + "%",
                "+" + Math.round((SMOD_RECOIL_MULT - 1f) * 100f) + "%",
                "-" + Math.round((1f - SMOD_MISSILE_ROF_MULT) * 100f) + "%");

        tooltip.addPara("Targeting System: Incompatible with Modernized Rangefinder or Adaptive Trajectory Analyzer.", Misc.getGrayColor(), pad);
    }

    @Override
    public boolean isApplicableToShip(ShipAPI ship) {
        if (ship == null || ship.getVariant() == null) return false;
        return !ship.getVariant().hasHullMod(CONFLICT_MOD) && !ship.getVariant().hasHullMod(CONFLICT_MOD_2) && super.isApplicableToShip(ship);
    }

    @Override
    public String getUnapplicableReason(ShipAPI ship) {
        if (ship == null || ship.getVariant() == null) return "Cannot be installed";
        if (ship.getVariant().hasHullMod(CONFLICT_MOD) || ship.getVariant().hasHullMod(CONFLICT_MOD_2)) {
            return "Comparable trajectory analysis or rangefinder system already present";
        }
        return super.getUnapplicableReason(ship);
    }

    @Override
    public String getDescriptionParam(int index, HullSize hullSize) {
        if (index == 0) return "archaic";
        if (index == 1) return "" + Math.round(RANGE_BONUS_COMPOSITE) + "%";
        if (index == 2) return "" + Math.round(RANGE_BONUS_MISSILE) + "%";
        if (index == 3) return "" + Math.round(Math.abs(WEAPON_TURN_RATE_PENALTY)) + "%";
        if (index == 4) return "" + Math.round((RECOIL_MULT - 1f) * 100f) + "%";
        if (index == 5) return "" + Math.round((1f - MISSILE_ROF_MULT) * 100f) + "%";
        return null;
    }

    @Override
    public boolean hasSModEffect() {
        return true;
    }

    @Override
    public String getSModDescriptionParam(int index, HullSize hullSize) {
        if (index == 0) return "+" + Math.round(SMOD_RANGE_BONUS_COMPOSITE) + "%";
        if (index == 1) return "+" + Math.round(SMOD_RANGE_BONUS_MISSILE) + "%";
        if (index == 2) return "-" + Math.round(Math.abs(SMOD_WEAPON_TURN_RATE_PENALTY)) + "%";
        if (index == 3) return "+" + Math.round((SMOD_RECOIL_MULT - 1f) * 100f) + "%";
        if (index == 4) return "-" + Math.round((1f - SMOD_MISSILE_ROF_MULT) * 100f) + "%";
        return null;
    }
}
