package data.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import java.awt.Color;
import java.util.HashSet;
import java.util.Set;

public class magellan_Engineering extends BaseHullMod {
    private static final Set<String> BLOCKED_HULLMODS = new HashSet<>(2);
    private static final String DEMIL = "magellan_engineering_civ";
    public static final float HEALTH_BONUS = 50.0f;
    public static final float ENGINE_HEALTH_BONUS = 25.0f;
    public static final float TURN_PENALTY = 10.0f;
    public static final float DMOD_AVOID_CHANCE = 15.0f;

    static {
        BLOCKED_HULLMODS.add("hardenedshieldemitter");
        BLOCKED_HULLMODS.add("armoredweapons");
    }

    public static void applyBaseArchitecture(MutableShipStatsAPI stats, String id) {
        if (stats == null) return;
        stats.getWeaponHealthBonus().modifyPercent(id, HEALTH_BONUS);
        stats.getEngineHealthBonus().modifyPercent(id, ENGINE_HEALTH_BONUS);
        stats.getWeaponTurnRateBonus().modifyMult(id, 1.0f - TURN_PENALTY * 0.01f);
        stats.getDynamic().getMod(Stats.DMOD_ACQUIRE_PROB_MOD).modifyMult(id, 1.0f - DMOD_AVOID_CHANCE * 0.01f);
    }

    public static void addBaseArchitectureTooltip(TooltipMakerAPI tooltip, Color sectionHL, Color sectionBG) {
        Color h = Misc.getHighlightColor();
        tooltip.addSectionHeading(Global.getSettings().getString("Hullmod", "magellan_EngTitle"), sectionHL, sectionBG, Alignment.MID, 10.0f);
        tooltip.addPara("- " + Global.getSettings().getString("Hullmod", "magellan_EngDesc1"), 10.0f, h, "50%");
        tooltip.addPara("- " + Global.getSettings().getString("Hullmod", "magellan_EngDesc3"), 2.0f, h, "25%");
        tooltip.addPara("- " + Global.getSettings().getString("Hullmod", "magellan_EngDesc4"), 2.0f, h, "15%");
        tooltip.addPara("- " + Global.getSettings().getString("Hullmod", "magellan_EngDesc2"), 2.0f, h, "10%");
    }

    public static void addBaseIncompatTooltip(TooltipMakerAPI tooltip) {
        Color bad = Misc.getNegativeHighlightColor();
        Color badbg = magellan_hullmodUtils.getNegativeBGColor();
        tooltip.addSectionHeading(Global.getSettings().getString("Hullmod", "magellan_IncompTitle"), bad, badbg, Alignment.MID, 10.0f);
        TooltipMakerAPI incompat = tooltip.beginImageWithText("graphics/Magellan/icons/tooltip/hullmod_incompatible.png", 40.0f);
        incompat.addPara(Global.getSettings().getString("Hullmod", "magellan_AllIncomp"), 2.0f);
        incompat.addPara("- " + Global.getSettings().getString("Hullmod", "magellan_IncompHS"), bad, 2.0f);
        incompat.addPara("- " + Global.getSettings().getString("Hullmod", "magellan_IncompAWM"), bad, 0.0f);
        tooltip.addImageWithText(10.0f);
    }

    @Override
    public int getDisplaySortOrder() {
        return 0;
    }

    @Override
    public int getDisplayCategoryIndex() {
        return 0;
    }

    @Override
    public void applyEffectsBeforeShipCreation(ShipAPI.HullSize hullSize, MutableShipStatsAPI stats, String id) {
        applyBaseArchitecture(stats, id);
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        addBaseArchitectureTooltip(tooltip, magellan_hullmodUtils.getMagellanHLColor(), magellan_hullmodUtils.getMagellanBGColor());
        addBaseIncompatTooltip(tooltip);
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
