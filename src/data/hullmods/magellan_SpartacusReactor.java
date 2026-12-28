package data.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import data.scripts.MagellanUtils;
import java.awt.Color;
import java.util.HashSet;
import java.util.Set;

public class magellan_SpartacusReactor extends BaseHullMod {
    private static final Set<String> BLOCKED_HULLMODS = new HashSet<>(2);
    private static final String DEMIL = "magellan_engineering_civ";

    // Bonus 2 (paired with LevellerRefit): Cryoflux Optics & Bays
    public static final float ENERGY_RANGE_BONUS = 75.0f;
    public static final float REPLACEMENT_RATE_DECREASE_MULT = 0.85f;

    // Tradeoffs 2 & 3 (paired with LevellerRefit): Volatile Core & Unshielded Cryoflux Emissions
    public static final float OVERLOAD_TIME_MULT = 1.15f;
    public static final float SENSOR_PROFILE_PERCENT = 20.0f;
    public static final float EMP_BASE_MULT = 0.75f;
    public static final float EMP_FLUX_SCALE = 0.50f;

    public static final Color JITTER_COLOR = new Color(50, 60, 255, 100);
    public static final Color JITTER_UNDER_COLOR = new Color(50, 60, 255, 155);

    static {
        BLOCKED_HULLMODS.add("expanded_deck_crew");
        BLOCKED_HULLMODS.add("fluxbreakers");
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

        // Bonus 2: Cryoflux Optics & Bays
        stats.getEnergyWeaponRangeBonus().modifyFlat(id, ENERGY_RANGE_BONUS);
        stats.getDynamic().getStat(Stats.REPLACEMENT_RATE_DECREASE_MULT).modifyMult(id, REPLACEMENT_RATE_DECREASE_MULT);

        // Tradeoffs 2 & 3: Volatile Core & Unshielded Cryoflux Emissions
        stats.getOverloadTimeMod().modifyMult(id, OVERLOAD_TIME_MULT);
        stats.getSensorProfile().modifyPercent(id, SENSOR_PROFILE_PERCENT);

        if (stats.getVariant() != null && (stats.getVariant().hasHullMod("safetyoverrides") || stats.getVariant().hasHullMod("eis_aquila"))) {
            stats.getShieldDamageTakenMult().modifyMult(id + "_so", 1.2f);
            stats.getOverloadTimeMod().modifyMult(id + "_so", 1.5f);
            stats.getShieldMalfunctionChance().modifyFlat(id + "_so", 0.01f);
            stats.getShieldMalfunctionFluxLevel().modifyFlat(id + "_so", 0.95f);
            stats.getDynamic().getStat("explosion_damage_mult").modifyMult(id + "_so", 3.0f);
            stats.getDynamic().getStat("explosion_radius_mult").modifyMult(id + "_so", 1.5f);
        }
    }

    @Override
    public void advanceInCombat(ShipAPI ship, float amount) {
        if (ship == null || !ship.isAlive() || ship.isHulk() || ship.getMutableStats() == null) return;
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine != null && engine.isPaused()) return;
        MutableShipStatsAPI stats = ship.getMutableStats();
        String id = "magellan_SpartacusReactor";
        float fluxlevel = ship.getFluxLevel();
        float hardfluxlevel = ship.getHardFluxLevel();
        stats.getEmpDamageTakenMult().modifyMult(id, EMP_BASE_MULT + EMP_FLUX_SCALE * fluxlevel);
        stats.getDynamic().getStat("explosion_radius_mult").modifyMult(id, 0.75f + 0.50f * hardfluxlevel);

        float jitterLevel = 0.0f;
        float jitterRangeBonus = 0.0f;
        if (fluxlevel >= 0.7f) {
            jitterLevel = MagellanUtils.lerp(0.0f, fluxlevel, Math.max(0.0f, -3.0f + 4.0f * hardfluxlevel));
            if (jitterLevel > 1.0f) {
                jitterLevel = 1.0f;
            }
            jitterRangeBonus = jitterLevel * 10.0f;
        }
        float jitterLevel2 = (float) Math.sqrt(jitterLevel);
        ship.setJitter(this, JITTER_COLOR, jitterLevel2, 3, 0.0f, jitterRangeBonus);
        ship.setJitterUnder(this, JITTER_UNDER_COLOR, jitterLevel2, 25, 0.0f, 7.0f + jitterRangeBonus);
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        Color pos = Misc.getPositiveHighlightColor();
        Color h = Misc.getHighlightColor();
        Color bad = Misc.getNegativeHighlightColor();
        Color badbg = magellan_hullmodUtils.getNegativeBGColor();
        Color empColor = magellan_hullmodUtils.getEMPHLColor();
        Color lev = magellan_hullmodUtils.getLevellerHLColor();
        Color levbg = magellan_hullmodUtils.getLevellerBGColor();

        tooltip.addSectionHeading(getString("SpartacusReactorTitle"), lev, levbg, Alignment.MID, 10.0f);
        tooltip.addPara("- " + getString("LevellerRefitDesc2"), 10.0f, pos, Math.round(ENERGY_RANGE_BONUS) + "su");
        tooltip.addPara("- " + getString("ClassicDesc2"), 2.0f, pos, getString("Classic2HL"));
        tooltip.addPara("- Overload duration increased by %s.", 2.0f, bad, Math.round((OVERLOAD_TIME_MULT - 1.0f) * 100.0f) + "%");
        tooltip.addPara("- Sensor profile increased by %s.", 2.0f, bad, Math.round(SENSOR_PROFILE_PERCENT) + "%");
        LabelAPI empLabel = tooltip.addPara("- " + getString("SpartacusReactorDesc3"), 2.0f, h, "75%", "125%");
        if (empLabel != null) {
            empLabel.setHighlight(getString("SpartacusReactor3HL"), "75%", "125%");
            empLabel.setHighlightColors(empColor, pos, bad);
        }
        tooltip.addPara("- " + getString("SpartacusReactorDesc4"), 2.0f, bad, getString("SpartacusReactor4HL"), "25%");
        tooltip.addPara("- Installing %s severely destabilizes reactor containment.", 2.0f, bad, "Safety Overrides");

        tooltip.addSectionHeading(getString("IncompTitle"), bad, badbg, Alignment.MID, 10.0f);
        TooltipMakerAPI incompat = tooltip.beginImageWithText("graphics/Magellan/icons/tooltip/hullmod_incompatible.png", 40.0f);
        incompat.addPara(getString("AllIncomp"), 2.0f);
        incompat.addPara("- " + getString("IncompEDC"), bad, 2.0f);
        incompat.addPara("- " + getString("IncompRFC"), bad, 0.0f);
        tooltip.addImageWithText(10.0f);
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

    @Override
    public boolean showInRefitScreenModPickerFor(ShipAPI ship) {
        return true;
    }

    @Override
    public boolean isApplicableToShip(ShipAPI ship) {
        if (ship == null || ship.getVariant() == null) return false;
        return !shipHasOtherModInCategory(ship, this.spec.getId(), "magellan_core_hullmod") && super.isApplicableToShip(ship);
    }

    @Override
    public String getUnapplicableReason(ShipAPI ship) {
        if (ship == null || ship.getVariant() == null) return "Cannot be installed";
        if (shipHasOtherModInCategory(ship, this.spec.getId(), "magellan_core_hullmod")) {
            return getString("MagSpecialCompat3");
        }
        return super.getUnapplicableReason(ship);
    }
}
