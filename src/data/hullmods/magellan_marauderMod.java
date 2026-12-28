package data.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;

import java.awt.Color;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class magellan_marauderMod extends BaseHullMod {
    // 2 Bonuses (Unique raider wolfpack profile — does NOT inherit military baseline)
    private static final Map<HullSize, Float> NAV = new EnumMap<>(HullSize.class);
    private static final Map<HullSize, Float> SPEED = new EnumMap<>(HullSize.class);
    public static final float RATE_DECREASE_MODIFIER = 15.0f;

    // 3 Tradeoffs
    public static final float MAINTENANCE_MULT = 1.15f;
    public static final float CR_LOSS_PERCENT = 15.0f;
    public static final float TURN_PENALTY = 10.0f;

    private static final Set<String> BLOCKED_HULLMODS = new HashSet<>();

    static {
        NAV.put(HullSize.DEFAULT, 0.0f);
        NAV.put(HullSize.FIGHTER, 1.0f);
        NAV.put(HullSize.FRIGATE, 2.0f);
        NAV.put(HullSize.DESTROYER, 2.0f);
        NAV.put(HullSize.CRUISER, 3.0f);
        NAV.put(HullSize.CAPITAL_SHIP, 4.0f);

        SPEED.put(HullSize.DEFAULT, 0.0f);
        SPEED.put(HullSize.FIGHTER, 5.0f);
        SPEED.put(HullSize.FRIGATE, 12.0f);
        SPEED.put(HullSize.DESTROYER, 9.0f);
        SPEED.put(HullSize.CRUISER, 6.0f);
        SPEED.put(HullSize.CAPITAL_SHIP, 3.0f);

        BLOCKED_HULLMODS.add("hardenedshieldemitter");
        BLOCKED_HULLMODS.add("armoredweapons");
    }

    @Override
    public int getDisplayCategoryIndex() {
        return 0;
    }

    @Override
    public int getDisplaySortOrder() {
        return 0;
    }

    private String getString(String key) {
        return Global.getSettings().getString("Hullmod", "magellan_" + key);
    }

    @Override
    public void applyEffectsBeforeShipCreation(HullSize hullSize, MutableShipStatsAPI stats, String id) {
        if (stats == null) return;

        // 2 Bonuses
        Float spd = hullSize != null ? SPEED.get(hullSize) : 0.0f;
        if (spd != null && spd > 0.0f && stats.getMaxSpeed() != null) {
            stats.getMaxSpeed().modifyFlat(id, spd);
        }
        Float navVal = hullSize != null ? NAV.get(hullSize) : 0.0f;
        if (navVal != null && navVal > 0.0f && stats.getDynamic() != null && stats.getDynamic().getMod(Stats.COORDINATED_MANEUVERS_FLAT) != null) {
            stats.getDynamic().getMod(Stats.COORDINATED_MANEUVERS_FLAT).modifyFlat(id, navVal);
        }
        if (stats.getDynamic() != null && stats.getDynamic().getStat(Stats.REPLACEMENT_RATE_DECREASE_MULT) != null) {
            stats.getDynamic().getStat(Stats.REPLACEMENT_RATE_DECREASE_MULT).modifyMult(id, 1.0f - RATE_DECREASE_MODIFIER / 100.0f);
        }

        // 3 Tradeoffs
        if (stats.getSuppliesPerMonth() != null) {
            stats.getSuppliesPerMonth().modifyMult(id, MAINTENANCE_MULT);
        }
        if (stats.getCRLossPerSecondPercent() != null) {
            stats.getCRLossPerSecondPercent().modifyPercent(id, CR_LOSS_PERCENT);
        }
        if (stats.getWeaponTurnRateBonus() != null) {
            stats.getWeaponTurnRateBonus().modifyMult(id, 1.0f - TURN_PENALTY * 0.01f);
        }
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        Color pos = Misc.getPositiveHighlightColor();
        Color bad = Misc.getNegativeHighlightColor();
        Color mrdr = magellan_hullmodUtils.getMarauderHLColor();
        Color mrdrbg = magellan_hullmodUtils.getMarauderBGColor();

        tooltip.addSectionHeading(getString("MarauderSubtitle"), mrdr, mrdrbg, Alignment.MID, 10.0f);
        tooltip.addPara("- " + getString("MarauderModDesc3"), 10.0f, pos,
                String.valueOf(Math.round(SPEED.get(HullSize.FRIGATE))),
                String.valueOf(Math.round(SPEED.get(HullSize.DESTROYER))),
                String.valueOf(Math.round(SPEED.get(HullSize.CRUISER))),
                String.valueOf(Math.round(SPEED.get(HullSize.CAPITAL_SHIP))));
        tooltip.addPara("- " + getString("MarauderModDesc2"), 2.0f, pos,
                Math.round(NAV.get(HullSize.FRIGATE)) + "%",
                Math.round(NAV.get(HullSize.DESTROYER)) + "%",
                Math.round(NAV.get(HullSize.CRUISER)) + "%",
                Math.round(NAV.get(HullSize.CAPITAL_SHIP)) + "%");
        tooltip.addPara("- " + getString("MarauderModDesc1"), 2.0f, pos, Math.round(RATE_DECREASE_MODIFIER) + "%");
        tooltip.addPara("- Monthly maintenance cost in supplies increased by %s.", 2.0f, bad, Math.round((MAINTENANCE_MULT - 1.0f) * 100.0f) + "%");
        tooltip.addPara("- Rate of CR degradation after peak performance increased by %s.", 2.0f, bad, Math.round(CR_LOSS_PERCENT) + "%");
        tooltip.addPara("- " + getString("EngDesc2"), 2.0f, bad, Math.round(TURN_PENALTY) + "%");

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
    }
}
