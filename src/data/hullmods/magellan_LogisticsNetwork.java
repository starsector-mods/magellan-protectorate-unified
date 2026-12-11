package data.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;

import java.awt.Color;
import java.util.EnumMap;
import java.util.Map;

public class magellan_LogisticsNetwork extends BaseHullMod {

    public static final String HULLMOD_ID = "magellan_logistics_network";
    public static final String MODIFIER_ID = "magellan_logistics_network_mod";
    public static final String EXCLUSIVE_CATEGORY = "magellan_exclusive_hullmod";

    // 2 Bonuses (local storage + fleet-wide supply/fuel discount, with marginal S-Mod increase)
    public static final float MAX_FLEET_DISCOUNT = 0.10f; // Max 10% fleet-wide maintenance/fuel reduction
    public static final float LOCAL_CARGO_BONUS = 10.0f;  // +10% cargo for the equipped ship
    public static final float LOCAL_FUEL_BONUS = 10.0f;   // +10% fuel capacity for the equipped ship
    public static final float SMOD_LOCAL_CARGO_BONUS = 14.0f;
    public static final float SMOD_LOCAL_FUEL_BONUS = 14.0f;

    // 3 Maluses (partially mitigated by S-Mod)
    public static final float MAX_CR_PENALTY = -0.08f;         // -8% Max CR
    public static final float SMOD_MAX_CR_PENALTY = -0.05f;    // -5% Max CR
    public static final float SENSOR_PROFILE_PENALTY = 30.0f;  // +30% sensor profile
    public static final float SMOD_SENSOR_PROFILE_PENALTY = 20.0f; // +20% sensor profile
    public static final float MIN_CREW_PENALTY = 15.0f;        // +15% minimum crew required
    public static final float SMOD_MIN_CREW_PENALTY = 10.0f;   // +10% minimum crew required

    private static final Map<ShipAPI.HullSize, Float> contribution = new EnumMap<>(ShipAPI.HullSize.class);
    private static final java.util.Set<String> COMPATIBLE_HULLMODS;

    static {
        contribution.put(ShipAPI.HullSize.DEFAULT, 0.0f);
        contribution.put(ShipAPI.HullSize.FIGHTER, 0.0f);
        contribution.put(ShipAPI.HullSize.FRIGATE, 0.005f);     // 0.5%
        contribution.put(ShipAPI.HullSize.DESTROYER, 0.010f);   // 1.0%
        contribution.put(ShipAPI.HullSize.CRUISER, 0.015f);     // 1.5%
        contribution.put(ShipAPI.HullSize.CAPITAL_SHIP, 0.025f);// 2.5%

        java.util.Set<String> set = new java.util.HashSet<>();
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
        COMPATIBLE_HULLMODS = java.util.Collections.unmodifiableSet(set);
    }

    public static float getContributionFor(ShipAPI.HullSize size) {
        if (size == null) return 0f;
        Float val = contribution.get(size);
        return val != null ? val : 0f;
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
        float cargo = isSMod ? SMOD_LOCAL_CARGO_BONUS : LOCAL_CARGO_BONUS;
        float fuel = isSMod ? SMOD_LOCAL_FUEL_BONUS : LOCAL_FUEL_BONUS;
        float crPen = isSMod ? SMOD_MAX_CR_PENALTY : MAX_CR_PENALTY;
        float sensorPen = isSMod ? SMOD_SENSOR_PROFILE_PENALTY : SENSOR_PROFILE_PENALTY;
        float crewPen = isSMod ? SMOD_MIN_CREW_PENALTY : MIN_CREW_PENALTY;

        if (stats.getCargoMod() != null) {
            stats.getCargoMod().modifyPercent(id, cargo);
        }
        if (stats.getFuelMod() != null) {
            stats.getFuelMod().modifyPercent(id, fuel);
        }
        if (stats.getMaxCombatReadiness() != null) {
            stats.getMaxCombatReadiness().modifyFlat(id, crPen);
        }
        if (stats.getSensorProfile() != null) {
            stats.getSensorProfile().modifyPercent(id, sensorPen);
        }
        if (stats.getMinCrewMod() != null) {
            stats.getMinCrewMod().modifyPercent(id, crewPen);
        }
    }

    private boolean hasCompatibleMagellanHull(ShipAPI ship) {
        if (ship == null || ship.getVariant() == null) return false;
        for (String hullmod : COMPATIBLE_HULLMODS) {
            if (ship.getVariant().hasHullMod(hullmod)) return true;
        }
        return false;
    }

    @Override
    public boolean isApplicableToShip(ShipAPI ship) {
        if (ship == null || ship.getVariant() == null) return false;
        if (ship.isFighter()) return false;
        if (shipHasOtherModInCategory(ship, HULLMOD_ID, EXCLUSIVE_CATEGORY)) {
            return false;
        }
        return hasCompatibleMagellanHull(ship) && super.isApplicableToShip(ship);
    }

    @Override
    public String getUnapplicableReason(ShipAPI ship) {
        if (ship == null || ship.getVariant() == null) return "Cannot be installed";
        if (ship.isFighter()) {
            return "Cannot be installed on fighters.";
        }
        if (shipHasOtherModInCategory(ship, HULLMOD_ID, EXCLUSIVE_CATEGORY)) {
            return "Can only install one proprietary Magellan hullmod at a time";
        }
        if (!hasCompatibleMagellanHull(ship)) {
            return "Must be installed on a Magellan Protectorate vessel";
        }
        return super.getUnapplicableReason(ship);
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        if (tooltip == null) return;

        float pad = 10.0f;
        float padS = 2.0f;
        Color h = Misc.getHighlightColor();
        Color pos = Misc.getPositiveHighlightColor();
        Color bad = Misc.getNegativeHighlightColor();
        Color story = Misc.getStoryOptionColor();
        Color mag = magellan_hullmodUtils.getMagellanHLColor();
        Color magbg = magellan_hullmodUtils.getMagellanBGColor();

        tooltip.addSectionHeading("Magellan Fleet Logistics Network", mag, magbg, Alignment.MID, pad);

        boolean isSMod = false;
        if (ship != null && ship.getMutableStats() != null) {
            isSMod = isSMod(ship.getMutableStats());
        }

        tooltip.addPara("Equips the ship with dedicated logistical telemetry and automated distribution relays, providing localized storage and fleet-wide efficiency at the cost of combat readiness:", pad);

        float cargoBonus = isSMod ? SMOD_LOCAL_CARGO_BONUS : LOCAL_CARGO_BONUS;
        float crPen = isSMod ? SMOD_MAX_CR_PENALTY : MAX_CR_PENALTY;
        float sensorPen = isSMod ? SMOD_SENSOR_PROFILE_PENALTY : SENSOR_PROFILE_PENALTY;
        float crewPen = isSMod ? SMOD_MIN_CREW_PENALTY : MIN_CREW_PENALTY;

        tooltip.addPara("• Local Hull: Increases cargo capacity and fuel storage by %s.",
                padS, pos, "+" + Math.round(cargoBonus) + "%");
        tooltip.addPara("• Fleet Network: Each equipped ship grants a fleet-wide reduction to %s and %s (stacks up to %s):",
                padS, Misc.getTextColor(), h,
                "monthly supply maintenance", "hyperspace fuel consumption", String.format("%.0f%%", MAX_FLEET_DISCOUNT * 100f));

        tooltip.addPara("    - Frigate: %s fleet reduction", padS, h, "+0.5%");
        tooltip.addPara("    - Destroyer: %s fleet reduction", padS, h, "+1.0%");
        tooltip.addPara("    - Cruiser: %s fleet reduction", padS, h, "+1.5%");
        tooltip.addPara("    - Capital Ship: %s fleet reduction", padS, h, "+2.5%");

        tooltip.addPara("• Reduces maximum combat readiness by %s due to non-combat space allocation.", padS, bad, "-" + Math.round(Math.abs(crPen) * 100f) + "%");
        tooltip.addPara("• Increases sensor profile by %s due to continuous telemetry beacon emissions.", padS, bad, "+" + Math.round(sensorPen) + "%");
        tooltip.addPara("• Increases minimum crew required by %s for dedicated logistics relay operators.", padS, bad, "+" + Math.round(crewPen) + "%");

        tooltip.addSectionHeading(isSMod ? "S-Mod Upgrade Active" : "S-Mod Bonus", story, magbg, Alignment.MID, pad);
        tooltip.addPara("• Marginally increases local cargo and fuel capacity bonus to %s.", padS, story, "+" + Math.round(SMOD_LOCAL_CARGO_BONUS) + "%");
        tooltip.addPara("• Mitigates max CR penalty to %s, sensor profile penalty to %s, and minimum crew penalty to %s.",
                padS, story,
                "-" + Math.round(Math.abs(SMOD_MAX_CR_PENALTY) * 100f) + "%",
                "+" + Math.round(SMOD_SENSOR_PROFILE_PENALTY) + "%",
                "+" + Math.round(SMOD_MIN_CREW_PENALTY) + "%");

        tooltip.addPara("Proprietary Magellan Hullmod: Can only be installed on Magellan Protectorate hulls. Mutually exclusive with other Magellan doctrine hullmods.", Misc.getGrayColor(), pad);

        if (Global.getSector() != null && Global.getSector().getPlayerFleet() != null) {
            float activeDiscount = calculateFleetDiscount(ship);
            if (activeDiscount > 0.0001f) {
                tooltip.addSectionHeading("Active Fleet Network Status", mag, magbg, Alignment.MID, pad);
                String pct = String.format("%.1f%%", activeDiscount * 100f);
                tooltip.addPara("Total Active Fleet Logistics Efficiency: %s", pad, Misc.getTextColor(), pos, pct);
            }
        }
    }

    private float calculateFleetDiscount(ShipAPI refitShip) {
        if (Global.getSector() == null || Global.getSector().getPlayerFleet() == null || Global.getSector().getPlayerFleet().getFleetData() == null) {
            return 0f;
        }
        float total = 0f;
        boolean refitFound = false;
        FleetMemberAPI refitMember = refitShip != null ? refitShip.getFleetMember() : null;

        for (FleetMemberAPI member : Global.getSector().getPlayerFleet().getFleetData().getMembersListCopy()) {
            if (member.isMothballed()) continue;
            boolean hasMod = false;
            ShipAPI.HullSize size = null;

            if (refitMember != null && member.getId().equals(refitMember.getId())) {
                refitFound = true;
                if (refitShip.getVariant() != null) {
                    hasMod = refitShip.getVariant().hasHullMod(HULLMOD_ID);
                }
                size = refitShip.getHullSize();
            } else {
                if (member.getVariant() != null) {
                    hasMod = member.getVariant().hasHullMod(HULLMOD_ID);
                }
                if (member.getHullSpec() != null) {
                    size = member.getHullSpec().getHullSize();
                }
            }

            if (hasMod && size != null) {
                total += getContributionFor(size);
            }
        }

        if (!refitFound && refitShip != null && refitShip.getVariant() != null && refitShip.getVariant().hasHullMod(HULLMOD_ID)) {
            total += getContributionFor(refitShip.getHullSize());
        }

        return Math.min(total, MAX_FLEET_DISCOUNT);
    }

    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if (index == 0) return "" + Math.round(LOCAL_CARGO_BONUS) + "%";
        if (index == 1) return String.format("%.0f%%", MAX_FLEET_DISCOUNT * 100f);
        if (index == 2) return "" + Math.round(Math.abs(MAX_CR_PENALTY) * 100f) + "%";
        if (index == 3) return "" + Math.round(SENSOR_PROFILE_PENALTY) + "%";
        if (index == 4) return "" + Math.round(MIN_CREW_PENALTY) + "%";
        return null;
    }

    @Override
    public boolean hasSModEffect() {
        return true;
    }

    @Override
    public String getSModDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if (index == 0) return "+" + Math.round(SMOD_LOCAL_CARGO_BONUS) + "%";
        if (index == 1) return "-" + Math.round(Math.abs(SMOD_MAX_CR_PENALTY) * 100f) + "%";
        if (index == 2) return "+" + Math.round(SMOD_SENSOR_PROFILE_PENALTY) + "%";
        if (index == 3) return "+" + Math.round(SMOD_MIN_CREW_PENALTY) + "%";
        return null;
    }
}
