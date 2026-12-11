package data.hullmods;

import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;

import java.awt.Color;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class magellan_Defense extends BaseHullMod {

    public static final String HULLMOD_ID = "magellan_defense_mod";
    public static final String EXCLUSIVE_CATEGORY = "magellan_exclusive_hullmod";

    // 2 Bonuses (plus marginal S-Mod increase)
    public static final float ARMOR_PERCENT_BONUS = 12.0f;
    public static final float SMOD_ARMOR_PERCENT_BONUS = 15.0f;
    public static final float HE_DAMAGE_MULT = 0.85f;           // -15% HE damage taken
    public static final float SMOD_HE_DAMAGE_MULT = 0.82f;      // -18% HE damage taken

    // 3 Maluses (partially mitigated by S-Mod)
    public static final float TOP_SPEED_PENALTY = -10.0f;       // -10% top speed
    public static final float SMOD_TOP_SPEED_PENALTY = -6.0f;   // -6% top speed
    public static final float MANEUVER_PENALTY = -15.0f;        // -15% maneuverability
    public static final float SMOD_MANEUVER_PENALTY = -10.0f;   // -10% maneuverability
    public static final float DISSIPATION_MULT = 0.90f;         // -10% flux dissipation
    public static final float SMOD_DISSIPATION_MULT = 0.94f;    // -6% flux dissipation

    private static final Set<String> COMPATIBLE_HULLMODS;

    static {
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
        float armorBonus = isSMod ? SMOD_ARMOR_PERCENT_BONUS : ARMOR_PERCENT_BONUS;
        float heMult = isSMod ? SMOD_HE_DAMAGE_MULT : HE_DAMAGE_MULT;
        float speedPen = isSMod ? SMOD_TOP_SPEED_PENALTY : TOP_SPEED_PENALTY;
        float manPen = isSMod ? SMOD_MANEUVER_PENALTY : MANEUVER_PENALTY;
        float dissMult = isSMod ? SMOD_DISSIPATION_MULT : DISSIPATION_MULT;

        if (stats.getArmorBonus() != null) {
            stats.getArmorBonus().modifyPercent(id, armorBonus);
        }
        if (stats.getHighExplosiveDamageTakenMult() != null) {
            stats.getHighExplosiveDamageTakenMult().modifyMult(id, heMult);
        }

        if (stats.getMaxSpeed() != null) {
            stats.getMaxSpeed().modifyPercent(id, speedPen);
        }
        if (stats.getAcceleration() != null) {
            stats.getAcceleration().modifyPercent(id, manPen);
        }
        if (stats.getDeceleration() != null) {
            stats.getDeceleration().modifyPercent(id, manPen);
        }
        if (stats.getTurnAcceleration() != null) {
            stats.getTurnAcceleration().modifyPercent(id, manPen);
        }
        if (stats.getMaxTurnRate() != null) {
            stats.getMaxTurnRate().modifyPercent(id, manPen);
        }
        if (stats.getFluxDissipation() != null) {
            stats.getFluxDissipation().modifyMult(id, dissMult);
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

        tooltip.addSectionHeading("Magellan Ablative Bulwark", mag, magbg, Alignment.MID, pad);

        boolean isSMod = false;
        if (ship != null && ship.getMutableStats() != null) {
            isSMod = isSMod(ship.getMutableStats());
        }

        TooltipMakerAPI text = tooltip.beginImageWithText("graphics/Magellan/icons/tooltip/magellan_hullmod_defense.png", 40.0f);
        if (text == null) text = tooltip;

        float armorBonus = isSMod ? SMOD_ARMOR_PERCENT_BONUS : ARMOR_PERCENT_BONUS;
        float heRed = (1f - (isSMod ? SMOD_HE_DAMAGE_MULT : HE_DAMAGE_MULT)) * 100f;
        float speedPen = isSMod ? SMOD_TOP_SPEED_PENALTY : TOP_SPEED_PENALTY;
        float manPen = isSMod ? SMOD_MANEUVER_PENALTY : MANEUVER_PENALTY;
        float dissPen = (1f - (isSMod ? SMOD_DISSIPATION_MULT : DISSIPATION_MULT)) * 100f;

        text.addPara("• Reinforces armor rating by %s.", padS, pos, "+" + Math.round(armorBonus) + "%");
        text.addPara("• Reduces High-Explosive damage taken by %s.", padS, pos, "-" + Math.round(heRed) + "%");
        text.addPara("• Reduces combat top speed by %s due to heavy ablative slab mass.", padS, bad, "" + Math.round(speedPen) + "%");
        text.addPara("• Reduces ship maneuverability by %s.", padS, bad, "" + Math.round(manPen) + "%");
        text.addPara("• Reduces flux dissipation by %s due to insulated hull radiator vents.", padS, bad, "-" + Math.round(dissPen) + "%");

        if (text != tooltip) {
            tooltip.addImageWithText(pad);
        }

        tooltip.addSectionHeading(isSMod ? "S-Mod Upgrade Active" : "S-Mod Bonus", story, magbg, Alignment.MID, pad);
        tooltip.addPara("• Marginally increases armor rating bonus to %s and High-Explosive damage reduction to %s.",
                padS, story, "+" + Math.round(SMOD_ARMOR_PERCENT_BONUS) + "%", "-" + Math.round((1f - SMOD_HE_DAMAGE_MULT) * 100f) + "%");
        tooltip.addPara("• Mitigates top speed penalty to %s, maneuverability penalty to %s, and flux dissipation penalty to %s.",
                padS, story,
                "" + Math.round(SMOD_TOP_SPEED_PENALTY) + "%",
                "" + Math.round(SMOD_MANEUVER_PENALTY) + "%",
                "-" + Math.round((1f - SMOD_DISSIPATION_MULT) * 100f) + "%");

        tooltip.addPara("Proprietary Magellan Hullmod: Can only be installed on Magellan Protectorate hulls. Mutually exclusive with other Magellan doctrine hullmods.", Misc.getGrayColor(), pad);

        LabelAPI label = tooltip.addPara("\"You can't take every hit on your chin, and if you try, you just end up on your back, wondering why the ceiling spins so fast.\"", quote, pad);
        if (label != null) {
            label.italicize(0.12f);
        }
        tooltip.addPara("      — attributed to Magellan boxer Romann Bermejo", attrib, padS);
    }

    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if (index == 0) return "" + Math.round(ARMOR_PERCENT_BONUS) + "%";
        if (index == 1) return "" + Math.round((1f - HE_DAMAGE_MULT) * 100f) + "%";
        if (index == 2) return "" + Math.round(Math.abs(TOP_SPEED_PENALTY)) + "%";
        if (index == 3) return "" + Math.round(Math.abs(MANEUVER_PENALTY)) + "%";
        if (index == 4) return "" + Math.round((1f - DISSIPATION_MULT) * 100f) + "%";
        return null;
    }

    @Override
    public boolean hasSModEffect() {
        return true;
    }

    @Override
    public String getSModDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if (index == 0) return "+" + Math.round(SMOD_ARMOR_PERCENT_BONUS) + "%";
        if (index == 1) return "-" + Math.round((1f - SMOD_HE_DAMAGE_MULT) * 100f) + "%";
        if (index == 2) return "-" + Math.round(Math.abs(SMOD_TOP_SPEED_PENALTY)) + "%";
        if (index == 3) return "-" + Math.round(Math.abs(SMOD_MANEUVER_PENALTY)) + "%";
        if (index == 4) return "-" + Math.round((1f - SMOD_DISSIPATION_MULT) * 100f) + "%";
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
