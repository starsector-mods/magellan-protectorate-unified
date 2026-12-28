package data.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import java.awt.Color;
import java.util.HashSet;
import java.util.Set;

public class magellan_DemilitarizedRefit extends BaseHullMod {
    private static final Set<String> BLOCKED_HULLMODS = new HashSet<>(2);

    // 2 Bonuses (Unique demilitarized profile — does NOT inherit military baseline)
    public static final float MAINTENANCE_MULT = 0.90f;
    public static final float MIN_CREW_MULT = 0.90f;

    // 3 Tradeoffs
    public static final float PROFILE_INCREASE = 35.0f;
    public static final float STRENGTH_DECREASE = 20.0f;
    public static final float WEAPON_HEALTH_PENALTY = -15.0f;

    static {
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
        stats.getSuppliesPerMonth().modifyMult(id, MAINTENANCE_MULT);
        stats.getFuelUseMod().modifyMult(id, MAINTENANCE_MULT);
        stats.getMinCrewMod().modifyMult(id, MIN_CREW_MULT);

        // 3 Tradeoffs
        stats.getSensorProfile().modifyPercent(id, PROFILE_INCREASE);
        stats.getSensorStrength().modifyMult(id, 1.0f - STRENGTH_DECREASE * 0.01f);
        stats.getWeaponHealthBonus().modifyPercent(id, WEAPON_HEALTH_PENALTY);
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        Color pos = Misc.getPositiveHighlightColor();
        Color bad = Misc.getNegativeHighlightColor();
        Color mag = magellan_hullmodUtils.getMagellanHLColor();
        Color magbg = magellan_hullmodUtils.getMagellanBGColor();

        tooltip.addSectionHeading(getString("DemilTitle"), mag, magbg, Alignment.MID, 10.0f);
        tooltip.addPara("- Monthly supplies and fuel consumption reduced by %s.", 10.0f, pos, Math.round((1.0f - MAINTENANCE_MULT) * 100.0f) + "%");
        tooltip.addPara("- Minimum crew requirement reduced by %s.", 2.0f, pos, Math.round((1.0f - MIN_CREW_MULT) * 100.0f) + "%");
        tooltip.addPara("- Sensor profile increased by %s.", 2.0f, bad, Math.round(PROFILE_INCREASE) + "%");
        tooltip.addPara("- Sensor strength reduced by %s.", 2.0f, bad, Math.round(STRENGTH_DECREASE) + "%");
        tooltip.addPara("- Weapon durability reduced by %s.", 2.0f, bad, Math.round(Math.abs(WEAPON_HEALTH_PENALTY)) + "%");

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
    }
}
