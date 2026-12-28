package data.hullmods.magellan;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import data.hullmods.MagellanBlockedHullmodDisplayScript;
import data.hullmods.magellan_Engineering;
import data.hullmods.magellan_hullmodUtils;

import java.awt.Color;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class YellowtailRefit extends BaseHullMod {
    // 2 Bonuses (Unique corporate charter profile — does NOT inherit military baseline)
    private static final Map<ShipAPI.HullSize, Float> SPEED = new EnumMap<>(ShipAPI.HullSize.class);
    public static final float DP_COST_MULT = 0.90f;

    // 3 Tradeoffs
    public static final float ARMOR_PENALTY = 12.0f;
    public static final float HULL_PENALTY = 8.0f;
    public static final float PEAK_CR_MULT = 0.90f;

    private static final Set<String> BLOCKED_HULLMODS = new HashSet<>();

    static {
        SPEED.put(ShipAPI.HullSize.DEFAULT, 0.0f);
        SPEED.put(ShipAPI.HullSize.FIGHTER, 0.0f);
        SPEED.put(ShipAPI.HullSize.FRIGATE, 12.0f);
        SPEED.put(ShipAPI.HullSize.DESTROYER, 9.0f);
        SPEED.put(ShipAPI.HullSize.CRUISER, 6.0f);
        SPEED.put(ShipAPI.HullSize.CAPITAL_SHIP, 3.0f);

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
        if (hullSize != null) {
            Float spd = SPEED.get(hullSize);
            if (spd != null && spd > 0f && stats.getMaxSpeed() != null) {
                stats.getMaxSpeed().modifyFlat(id, spd);
            }
        }
        if (stats.getDynamic() != null && stats.getDynamic().getMod(Stats.DEPLOYMENT_POINTS_MOD) != null) {
            stats.getDynamic().getMod(Stats.DEPLOYMENT_POINTS_MOD).modifyMult(id, DP_COST_MULT);
        }
        if (stats.getSuppliesToRecover() != null) {
            stats.getSuppliesToRecover().modifyMult(id, DP_COST_MULT);
        }

        // 3 Tradeoffs
        if (stats.getArmorBonus() != null) {
            stats.getArmorBonus().modifyPercent(id, -ARMOR_PENALTY);
        }
        if (stats.getHullBonus() != null) {
            stats.getHullBonus().modifyPercent(id, -HULL_PENALTY);
        }
        if (stats.getPeakCRDuration() != null) {
            stats.getPeakCRDuration().modifyMult(id, PEAK_CR_MULT);
        }
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        Color pos = Misc.getPositiveHighlightColor();
        Color bad = Misc.getNegativeHighlightColor();
        Color tmc = magellan_hullmodUtils.getTichelHLColor();
        Color tmcbg = magellan_hullmodUtils.getTichelBGColor();

        tooltip.addSectionHeading(getString("YellowtailModTitle"), tmc, tmcbg, Alignment.MID, 10.0f);
        tooltip.addPara("- " + getString("YellowtailModDesc5"), 10.0f, pos, "12", "9", "6", "3");
        tooltip.addPara("- Deployment cost and recovery supply cost reduced by %s.", 2.0f, pos, Math.round((1.0f - DP_COST_MULT) * 100.0f) + "%");
        tooltip.addPara("- Base armor rating reduced by %s.", 2.0f, bad, Math.round(ARMOR_PENALTY) + "%");
        tooltip.addPara("- Base hull integrity reduced by %s.", 2.0f, bad, Math.round(HULL_PENALTY) + "%");
        tooltip.addPara("- Peak performance time reduced by %s.", 2.0f, bad, Math.round((1.0f - PEAK_CR_MULT) * 100.0f) + "%");

        magellan_Engineering.addBaseIncompatTooltip(tooltip);
    }

    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        if (ship == null || ship.getVariant() == null) return;
        for (String tmp : BLOCKED_HULLMODS) {
            if (ship.getVariant().getHullMods().contains(tmp)) {
                ship.getVariant().removeMod(tmp);
                MagellanBlockedHullmodDisplayScript.showBlocked(ship);
            }
        }
        if (ship.getVariant().getHullMods().contains("magellan_engineering_civ")) {
            ship.getVariant().removeMod("magellan_engineering_civ");
        }
    }
}
