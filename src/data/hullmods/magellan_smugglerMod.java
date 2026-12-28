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

public class magellan_smugglerMod extends BaseHullMod {
    // 2 Bonuses (Unique black-market profile — does NOT inherit military baseline)
    private static final Map<HullSize, Float> SPEED = new EnumMap<>(HullSize.class);
    public static final float RECOIL_BONUS = 15.0f;
    public static final float VENT_RATE_BONUS = 12.0f;

    // 3 Tradeoffs
    public static final float MAINTENANCE_MULT = 1.20f;
    public static final float ARMOR_PENALTY = 10.0f;
    public static final float DMOD_CHANCE_INCREASE = 15.0f;

    private static final Set<String> BLOCKED_HULLMODS = new HashSet<>();

    static {
        SPEED.put(HullSize.DEFAULT, 0.0f);
        SPEED.put(HullSize.FIGHTER, 0.0f);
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
        stats.getMaxRecoilMult().modifyMult(id, 1.0f - (0.01f * RECOIL_BONUS));
        stats.getRecoilPerShotMult().modifyMult(id, 1.0f - (0.01f * RECOIL_BONUS));
        stats.getRecoilDecayMult().modifyPercent(id, RECOIL_BONUS);
        stats.getVentRateMult().modifyPercent(id, VENT_RATE_BONUS);

        // 3 Tradeoffs
        if (stats.getSuppliesPerMonth() != null) {
            stats.getSuppliesPerMonth().modifyMult(id, MAINTENANCE_MULT);
        }
        if (stats.getArmorBonus() != null) {
            stats.getArmorBonus().modifyPercent(id, -ARMOR_PENALTY);
        }
        if (stats.getDynamic() != null && stats.getDynamic().getMod(Stats.DMOD_ACQUIRE_PROB_MOD) != null) {
            stats.getDynamic().getMod(Stats.DMOD_ACQUIRE_PROB_MOD).modifyMult(id, 1.0f + (0.01f * DMOD_CHANCE_INCREASE));
        }
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        Color pos = Misc.getPositiveHighlightColor();
        Color bad = Misc.getNegativeHighlightColor();
        Color smug = magellan_hullmodUtils.getSmugglerHLColor();
        Color smugbg = magellan_hullmodUtils.getSmugglerBGColor();

        tooltip.addSectionHeading(getString("SmugglerSubtitle"), smug, smugbg, Alignment.MID, 10.0f);
        tooltip.addPara("- " + getString("SmugglerModDesc4"), 10.0f, pos,
                String.valueOf(Math.round(SPEED.get(HullSize.FRIGATE))),
                String.valueOf(Math.round(SPEED.get(HullSize.DESTROYER))),
                String.valueOf(Math.round(SPEED.get(HullSize.CRUISER))),
                String.valueOf(Math.round(SPEED.get(HullSize.CAPITAL_SHIP))));
        tooltip.addPara("- " + getString("SmugglerModDesc2"), 2.0f, pos, Math.round(RECOIL_BONUS) + "%");
        tooltip.addPara("- " + getString("SmugglerModDesc3"), 2.0f, pos, Math.round(VENT_RATE_BONUS) + "%");
        tooltip.addPara("- " + getString("SmugglerModDesc5"), 2.0f, bad, Math.round((MAINTENANCE_MULT - 1.0f) * 100.0f) + "%");
        tooltip.addPara("- Base armor rating reduced by %s.", 2.0f, bad, Math.round(ARMOR_PENALTY) + "%");
        tooltip.addPara("- Chances of D-mods on recovery increased by %s.", 2.0f, bad, Math.round(DMOD_CHANCE_INCREASE) + "%");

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
