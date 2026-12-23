package data.scripts;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.util.Misc;

// written by CrashToDesktop

public class MagellanModPlugin extends BaseModPlugin {

    @Override
    public void onGameLoad(boolean newGame) {
        if (!Global.getSector().hasScript(data.scripts.magellan_LogisticsNetworkScript.class)) {
            Global.getSector().addScript(new data.scripts.magellan_LogisticsNetworkScript());
        }
        data.scripts.campaign.intel.magellan_NecksnapperIntel.ensureExists();
    }

    @Override
    public void onApplicationLoad() {
        boolean haveMechs = Global.getSettings().getModManager().isModEnabled("armaa");

        // these are here purely because Apache Open Office hates a single quotation mark at the start of a new line
        Global.getSettings().getHullModSpec("magellan_duncanMod").setDisplayName("'Duncan' Testbed");
        Global.getSettings().getHullModSpec("magellan_rusalkaMod").setDisplayName("Ascendant Spartacus Reactor");

        if (haveMechs) {
            /*
             * adds ArmaA Strikecraft and/or WINGCOM hullmods to certain ships
             * this was done before with an adder hullmod, but a new issue came up where the built-in wing wouldn't appear in non-player fleets
             */

            // Hada
            addBuiltInModToHulls("magellan_corvette_strikecraft_marauder", "strikeCraft");
            addPermaModToVariant("magellan_corvette_strikecraft_marauder_custom", "strikeCraft");

            addBuiltInModToHulls("magellan_corvette_strikecraft_marauder", "armaa_wingCommander");
            addPermaModToVariant("magellan_corvette_strikecraft_marauder_custom", "armaa_wingCommander");

            // Niun
            addBuiltInModToHulls("magellan_hvyfighter_strikecraft_marauder", "strikeCraft");
            addPermaModToVariant("magellan_hvyfighter_strikecraft_marauder_custom", "strikeCraft");

            addBuiltInModToHulls("magellan_hvyfighter_strikecraft_marauder", "armaa_wingCommander");
            addPermaModToVariant("magellan_hvyfighter_strikecraft_marauder_custom", "armaa_wingCommander");

            // Kaplan
            addBuiltInModToHulls("magellan_carrier_marauder", "armaa_wingCommander");
            addPermaModToVariant("magellan_carrier_marauder_custom", "armaa_wingCommander");

            // Hager [LV]
            addBuiltInModToHulls("magellan_carrier_leveller", "armaa_wingCommander");
            addPermaModToVariant("magellan_carrier_leveller_mass", "armaa_wingCommander");

            // Bastardsword [LV]
            addBuiltInModToHulls("magellan_corvette_strikecraft_leveller", "strikeCraft");
            addPermaModToVariant("magellan_corvette_strikecraft_leveller_attack", "strikeCraft");
            addPermaModToVariant("magellan_corvette_strikecraft_leveller_support", "strikeCraft");

            addBuiltInModToHulls("magellan_corvette_strikecraft_leveller", "armaa_wingCommander");
            addPermaModToVariant("magellan_corvette_strikecraft_leveller_attack", "armaa_wingCommander");
            addPermaModToVariant("magellan_corvette_strikecraft_leveller_support", "armaa_wingCommander");
        }
    }

    // Starsector clones every hull into a separate "<id>_default_D" hull while loading, before onApplicationLoad runs.
    // Salvaged ships with D-mods use that clone, so built-in mods added here must be applied to both base and D-hull specs.
    private static void addBuiltInModToHulls(String hullId, String modId) {
        String dHullId = hullId + Misc.D_HULL_SUFFIX;
        for (ShipHullSpecAPI spec : Global.getSettings().getAllShipHullSpecs()) {
            if (spec == null) continue;
            if (hullId.equals(spec.getHullId()) || dHullId.equals(spec.getHullId())) {
                if (!spec.isBuiltInMod(modId)) {
                    spec.addBuiltInMod(modId);
                }
            }
        }
    }

    private static void addPermaModToVariant(String variantId, String modId) {
        ShipVariantAPI variant = Global.getSettings().getVariant(variantId);
        if (variant != null && !variant.hasHullMod(modId)) {
            variant.addPermaMod(modId);
        }
    }
}
