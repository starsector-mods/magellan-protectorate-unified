package data.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import java.awt.Color;
import java.util.HashSet;
import java.util.Set;

public class magellan_StartigerUpgrade extends BaseHullMod {
    private static final Set<String> BLOCKED_HULLMODS = new HashSet<>(2);
    private static final String DEMIL = "magellan_engineering_civ";

    // 2 Bonuses (Royal Heavy Guard Elite, stacked on shared Magellan baseline)
    public static final float HE_DAMAGE_MULT = 0.85f;
    public static final float HE_REDUCTION = 15.0f;
    public static final float EMP_DAMAGE_MULT = 0.85f;
    public static final float EMP_REDUCTION = 15.0f;

    // 3 Slightly Worse Tradeoffs
    public static final float SPEED_PENALTY_PERCENT = -8.0f;
    public static final float MANEUVER_PENALTY_PERCENT = -10.0f;
    public static final float SENSOR_PROFILE_PERCENT = 15.0f;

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
        magellan_Engineering.applyBaseArchitecture(stats, id);

        // 2 Bonuses
        stats.getHighExplosiveDamageTakenMult().modifyMult(id, HE_DAMAGE_MULT);
        stats.getEmpDamageTakenMult().modifyMult(id, EMP_DAMAGE_MULT);

        // 3 Tradeoffs
        stats.getMaxSpeed().modifyPercent(id, SPEED_PENALTY_PERCENT);
        stats.getAcceleration().modifyPercent(id, MANEUVER_PENALTY_PERCENT);
        stats.getDeceleration().modifyPercent(id, MANEUVER_PENALTY_PERCENT);
        stats.getTurnAcceleration().modifyPercent(id, MANEUVER_PENALTY_PERCENT);
        stats.getMaxTurnRate().modifyPercent(id, MANEUVER_PENALTY_PERCENT);
        stats.getSensorProfile().modifyPercent(id, SENSOR_PROFILE_PERCENT);
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        Color pos = Misc.getPositiveHighlightColor();
        Color empColor = magellan_hullmodUtils.getEMPHLColor();
        Color bad = Misc.getNegativeHighlightColor();
        Color skt = magellan_hullmodUtils.getSkytigerHLColor();
        Color sktbg = magellan_hullmodUtils.getSkytigerBGColor();

        magellan_Engineering.addBaseArchitectureTooltip(tooltip, skt, sktbg);

        LabelAPI label = tooltip.addPara("——— " + getString("StartigerModTitle") + " ———", skt, 4.0f);
        if (label != null) label.setAlignment(Alignment.MID);
        tooltip.addPara("- High Explosive damage taken reduced by %s.", 4.0f, pos, Math.round(HE_REDUCTION) + "%");
        LabelAPI empLabel = tooltip.addPara("- EMP damage taken reduced by %s.", 2.0f, pos, Math.round(EMP_REDUCTION) + "%");
        if (empLabel != null) {
            empLabel.setHighlight("EMP", Math.round(EMP_REDUCTION) + "%");
            empLabel.setHighlightColors(empColor, pos);
        }
        tooltip.addPara("- Top speed reduced by %s.", 2.0f, bad, Math.round(Math.abs(SPEED_PENALTY_PERCENT)) + "%");
        tooltip.addPara("- Maneuverability reduced by %s.", 2.0f, bad, Math.round(Math.abs(MANEUVER_PENALTY_PERCENT)) + "%");
        tooltip.addPara("- Sensor profile increased by %s.", 2.0f, bad, Math.round(SENSOR_PROFILE_PERCENT) + "%");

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
