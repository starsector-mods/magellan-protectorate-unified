package data.hullmods;

import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;

import java.awt.Color;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class magellan_Fighter extends BaseHullMod {

    public static final String HULLMOD_ID = "magellan_fighter_mod";
    public static final String EXCLUSIVE_CATEGORY = "magellan_exclusive_hullmod";

    // 2 Bonuses (plus marginal S-Mod increase)
    public static final float REFIT_TIME_MULT = 0.85f;           // -15% fighter refit time
    public static final float SMOD_REFIT_TIME_MULT = 0.82f;      // -18% fighter refit time
    public static final float RECOVERY_RATE_BONUS = 15.0f;       // +15% replacement rate recovery speed
    public static final float SMOD_RECOVERY_RATE_BONUS = 20.0f;  // +20% replacement rate recovery speed

    // 3 Maluses (partially mitigated by S-Mod)
    public static final float HULL_PENALTY = -10.0f;             // -10% hull integrity
    public static final float SMOD_HULL_PENALTY = -6.0f;         // -6% hull integrity
    public static final float FLUX_CAPACITY_MULT = 0.90f;        // -10% flux capacity
    public static final float SMOD_FLUX_CAPACITY_MULT = 0.94f;   // -6% flux capacity
    public static final float CREW_LOSS_PENALTY = 25.0f;         // +25% fighter crew casualties
    public static final float SMOD_CREW_LOSS_PENALTY = 15.0f;    // +15% fighter crew casualties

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
        float refitMult = isSMod ? SMOD_REFIT_TIME_MULT : REFIT_TIME_MULT;
        float recoveryBonus = isSMod ? SMOD_RECOVERY_RATE_BONUS : RECOVERY_RATE_BONUS;
        float hullPen = isSMod ? SMOD_HULL_PENALTY : HULL_PENALTY;
        float fluxCapMult = isSMod ? SMOD_FLUX_CAPACITY_MULT : FLUX_CAPACITY_MULT;
        float crewLossPen = isSMod ? SMOD_CREW_LOSS_PENALTY : CREW_LOSS_PENALTY;

        if (stats.getFighterRefitTimeMult() != null) {
            stats.getFighterRefitTimeMult().modifyMult(id, refitMult);
        }

        if (stats.getDynamic() != null) {
            if (stats.getDynamic().getStat(Stats.REPLACEMENT_RATE_INCREASE_MULT) != null) {
                stats.getDynamic().getStat(Stats.REPLACEMENT_RATE_INCREASE_MULT).modifyPercent(id, recoveryBonus);
            }
            if (stats.getDynamic().getStat(Stats.FIGHTER_CREW_LOSS_MULT) != null) {
                stats.getDynamic().getStat(Stats.FIGHTER_CREW_LOSS_MULT).modifyPercent(id, crewLossPen);
            }
        }

        if (stats.getHullBonus() != null) {
            stats.getHullBonus().modifyPercent(id, hullPen);
        }

        if (stats.getFluxCapacity() != null) {
            stats.getFluxCapacity().modifyMult(id, fluxCapMult);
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

        tooltip.addSectionHeading("Magellan Heavy Strike Catapult", mag, magbg, Alignment.MID, pad);

        boolean isSMod = false;
        if (ship != null && ship.getMutableStats() != null) {
            isSMod = isSMod(ship.getMutableStats());
        }

        TooltipMakerAPI text = tooltip.beginImageWithText("graphics/Magellan/icons/tooltip/magellan_hullmod_fighter.png", 40.0f);
        if (text == null) text = tooltip;

        float refitRed = (1f - (isSMod ? SMOD_REFIT_TIME_MULT : REFIT_TIME_MULT)) * 100f;
        float recRate = isSMod ? SMOD_RECOVERY_RATE_BONUS : RECOVERY_RATE_BONUS;
        float hullPen = isSMod ? SMOD_HULL_PENALTY : HULL_PENALTY;
        float fluxPen = (1f - (isSMod ? SMOD_FLUX_CAPACITY_MULT : FLUX_CAPACITY_MULT)) * 100f;
        float crewPen = isSMod ? SMOD_CREW_LOSS_PENALTY : CREW_LOSS_PENALTY;

        text.addPara("• Reduces fighter refit time by %s.", padS, pos, "-" + Math.round(refitRed) + "%");
        text.addPara("• Accelerates fighter replacement rate recovery speed by %s.", padS, pos, "+" + Math.round(recRate) + "%");
        text.addPara("• Reduces ship hull integrity by %s due to internal magnetic catapult rail conduits.",
                padS, bad, "" + Math.round(hullPen) + "%");
        text.addPara("• Reduces ship flux capacity by %s due to catapult capacitor draw.",
                padS, bad, "-" + Math.round(fluxPen) + "%");
        text.addPara("• Increases fighter crew casualties suffered when strike craft are destroyed by %s.",
                padS, bad, "+" + Math.round(crewPen) + "%");

        if (text != tooltip) {
            tooltip.addImageWithText(pad);
        }

        tooltip.addSectionHeading(isSMod ? "S-Mod Upgrade Active" : "S-Mod Bonus", story, magbg, Alignment.MID, pad);
        tooltip.addPara("• Marginally improves fighter refit time reduction to %s and replacement recovery speed to %s.",
                padS, story, "-" + Math.round((1f - SMOD_REFIT_TIME_MULT) * 100f) + "%", "+" + Math.round(SMOD_RECOVERY_RATE_BONUS) + "%");
        tooltip.addPara("• Mitigates hull integrity penalty to %s, flux capacity penalty to %s, and crew casualty penalty to %s.",
                padS, story,
                "" + Math.round(SMOD_HULL_PENALTY) + "%",
                "-" + Math.round((1f - SMOD_FLUX_CAPACITY_MULT) * 100f) + "%",
                "+" + Math.round(SMOD_CREW_LOSS_PENALTY) + "%");

        tooltip.addPara("Proprietary Magellan Hullmod: Requires carrier bays and a Magellan Protectorate hull. Mutually exclusive with other Magellan doctrine hullmods.", Misc.getGrayColor(), pad);

        LabelAPI label = tooltip.addPara("\"You know what goes through a fighter pilot's head in combat? As little as possible, if she's good. Every thought is practical — or you die.\"", quote, pad);
        if (label != null) {
            label.italicize(0.12f);
        }
        tooltip.addPara("      — Maiellen Sxown, Protectorate Times interview", attrib, padS);
    }

    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if (index == 0) return "" + Math.round((1f - REFIT_TIME_MULT) * 100f) + "%";
        if (index == 1) return "" + Math.round(RECOVERY_RATE_BONUS) + "%";
        if (index == 2) return "" + Math.round(Math.abs(HULL_PENALTY)) + "%";
        if (index == 3) return "" + Math.round((1f - FLUX_CAPACITY_MULT) * 100f) + "%";
        if (index == 4) return "" + Math.round(CREW_LOSS_PENALTY) + "%";
        return null;
    }

    @Override
    public boolean hasSModEffect() {
        return true;
    }

    @Override
    public String getSModDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if (index == 0) return "-" + Math.round((1f - SMOD_REFIT_TIME_MULT) * 100f) + "%";
        if (index == 1) return "+" + Math.round(SMOD_RECOVERY_RATE_BONUS) + "%";
        if (index == 2) return "-" + Math.round(Math.abs(SMOD_HULL_PENALTY)) + "%";
        if (index == 3) return "-" + Math.round((1f - SMOD_FLUX_CAPACITY_MULT) * 100f) + "%";
        if (index == 4) return "+" + Math.round(SMOD_CREW_LOSS_PENALTY) + "%";
        return null;
    }

    @Override
    public boolean showInRefitScreenModPickerFor(ShipAPI ship) {
        return true;
    }

    @Override
    public boolean isApplicableToShip(ShipAPI ship) {
        if (ship == null || ship.getVariant() == null || ship.getHullSpec() == null) return false;
        if (shipHasOtherModInCategory(ship, HULLMOD_ID, EXCLUSIVE_CATEGORY)) {
            return false;
        }
        if (ship.getHullSpec().getFighterBays() <= 0) {
            return false;
        }
        if (ship.getVariant().hasHullMod("phasefield")) {
            return false;
        }
        return hasCompatibleMagellanHull(ship) && super.isApplicableToShip(ship);
    }

    @Override
    public String getUnapplicableReason(ShipAPI ship) {
        if (ship == null || ship.getVariant() == null || ship.getHullSpec() == null) return "Cannot be installed";
        if (ship.getHullSpec().getFighterBays() <= 0) {
            return "Ship does not have standard fighter bays";
        }
        if (ship.getVariant().hasHullMod("phasefield")) {
            return "Cannot be installed on a phase ship";
        }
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
