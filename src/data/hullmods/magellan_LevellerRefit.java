package data.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import java.awt.Color;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class magellan_LevellerRefit extends BaseHullMod {
    private static final Set<String> BLOCKED_HULLMODS = new HashSet<>(2);
    private static final String DEMIL = "magellan_engineering_civ";

    // Unique guerrilla retrofit profile (paired with SpartacusReactor as 2 bonuses / 3 tradeoffs total)
    public static final float ARMOR_PENALTY = 15.0f;
    public static final float MANEUVER_BONUS = 10.0f;
    private static final Map<ShipAPI.HullSize, Float> FLUX_DISS = new EnumMap<>(ShipAPI.HullSize.class);

    static {
        FLUX_DISS.put(ShipAPI.HullSize.DEFAULT, 0.0f);
        FLUX_DISS.put(ShipAPI.HullSize.FIGHTER, 0.0f);
        FLUX_DISS.put(ShipAPI.HullSize.FRIGATE, 12.0f);
        FLUX_DISS.put(ShipAPI.HullSize.DESTROYER, 24.0f);
        FLUX_DISS.put(ShipAPI.HullSize.CRUISER, 36.0f);
        FLUX_DISS.put(ShipAPI.HullSize.CAPITAL_SHIP, 60.0f);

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

        // Bonus 1 (paired with SpartacusReactor): Guerrilla Capacitors & Thrusters
        Float fluxDiss = hullSize != null ? FLUX_DISS.get(hullSize) : null;
        if (fluxDiss != null && fluxDiss > 0.0f && stats.getFluxDissipation() != null) {
            stats.getFluxDissipation().modifyFlat(id, fluxDiss);
        }
        stats.getAcceleration().modifyPercent(id, MANEUVER_BONUS);
        stats.getDeceleration().modifyPercent(id, MANEUVER_BONUS);
        stats.getTurnAcceleration().modifyPercent(id, MANEUVER_BONUS);
        stats.getMaxTurnRate().modifyPercent(id, MANEUVER_BONUS);

        // Tradeoff 1: Stripped rebel armor plating
        stats.getArmorBonus().modifyPercent(id, -ARMOR_PENALTY);
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        Color pos = Misc.getPositiveHighlightColor();
        Color bad = Misc.getNegativeHighlightColor();
        Color lev = magellan_hullmodUtils.getLevellerHLColor();
        Color levbg = magellan_hullmodUtils.getLevellerBGColor();

        tooltip.addSectionHeading(getString("LevellerRefitTitle"), lev, levbg, Alignment.MID, 10.0f);
        tooltip.addPara("- " + getString("LevellerRefitDesc3"), 10.0f, pos, "12", "24", "36", "60");
        tooltip.addPara("- " + getString("LevellerRefitDesc4"), 2.0f, pos, Math.round(MANEUVER_BONUS) + "%");
        tooltip.addPara("- Base armor rating decreased by %s.", 2.0f, bad, Math.round(ARMOR_PENALTY) + "%");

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
