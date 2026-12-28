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

public class magellan_BlackcollarUpgrade extends BaseHullMod {
    private static final Set<String> BLOCKED_HULLMODS = new HashSet<>(2);
    private static final String DEMIL = "magellan_engineering_civ";

    // 2 Bonuses (Covert Shock-Assault Elite, stacked on shared Magellan baseline)
    public static final float PROFILE_DECREASE = 20.0f;
    public static final float ROF_BONUS = 8.0f;

    // 3 Slightly Worse Tradeoffs
    public static final float MAINTENANCE_MULT = 1.20f;
    public static final float FLUX_CAP_MULT = 0.90f;
    public static final float PEAK_CR_MULT = 0.90f;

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
        stats.getSensorProfile().modifyMult(id, 1.0f - PROFILE_DECREASE * 0.01f);
        stats.getBallisticRoFMult().modifyPercent(id, ROF_BONUS);
        stats.getEnergyRoFMult().modifyPercent(id, ROF_BONUS);

        // 3 Tradeoffs
        if (stats.getSuppliesPerMonth() != null) {
            stats.getSuppliesPerMonth().modifyMult(id, MAINTENANCE_MULT);
        }
        if (stats.getFluxCapacity() != null) {
            stats.getFluxCapacity().modifyMult(id, FLUX_CAP_MULT);
        }
        if (stats.getPeakCRDuration() != null) {
            stats.getPeakCRDuration().modifyMult(id, PEAK_CR_MULT);
        }

        if (stats.getVariant() != null) {
            BlackcollarFlightDeckUtils.handleVariantRefit(stats.getVariant());
        }
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        Color pos = Misc.getPositiveHighlightColor();
        Color bad = Misc.getNegativeHighlightColor();
        Color bcr = magellan_hullmodUtils.getBlackcollarHLColor();
        Color bcrbg = magellan_hullmodUtils.getBlackcollarBGColor();

        magellan_Engineering.addBaseArchitectureTooltip(tooltip, bcr, bcrbg);

        LabelAPI label = tooltip.addPara("——— " + getString("BlackcollarSubtitle") + " ———", bcr, 4.0f);
        if (label != null) label.setAlignment(Alignment.MID);
        tooltip.addPara("- Sensor profile reduced by %s.", 4.0f, pos, Math.round(PROFILE_DECREASE) + "%");
        tooltip.addPara("- Ballistic and energy weapon rate of fire increased by %s.", 2.0f, pos, Math.round(ROF_BONUS) + "%");
        tooltip.addPara("- Monthly maintenance cost in supplies increased by %s.", 2.0f, bad, Math.round((MAINTENANCE_MULT - 1.0f) * 100.0f) + "%");
        tooltip.addPara("- Flux capacity reduced by %s.", 2.0f, bad, Math.round((1.0f - FLUX_CAP_MULT) * 100.0f) + "%");
        tooltip.addPara("- Peak performance time reduced by %s.", 2.0f, bad, Math.round((1.0f - PEAK_CR_MULT) * 100.0f) + "%");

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
        BlackcollarFlightDeckUtils.handleVariantRefit(ship.getVariant());
    }
}
