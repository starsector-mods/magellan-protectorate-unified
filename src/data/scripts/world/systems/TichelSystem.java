package data.scripts.world.systems;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.procgen.NebulaEditor;
import com.fs.starfarer.api.impl.campaign.terrain.BaseTiledTerrain;
import com.fs.starfarer.api.impl.campaign.terrain.HyperspaceTerrainPlugin;
import com.fs.starfarer.api.util.Misc;
import data.scripts.world.AddMarketplace;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import org.lwjgl.util.vector.Vector2f;

public class TichelSystem {
    private static final float MIN_SYSTEM_SEPARATION = 2200f;

    static Vector2f pickNonOverlappingLocation(SectorAPI sector) {
        float baseX = -4000f;
        float baseY = 31000f;
        if (sector != null) {
            StarSystemAPI khamn = sector.getStarSystem("Khamn");
            if (khamn != null && khamn.getLocation() != null) {
                // Northwest quadrant relative to Khamn — clear of Khamn, Rose, Tertius, Secundus, and Karic
                baseX = khamn.getLocation().x - 2600f;
                baseY = khamn.getLocation().y + 2400f;
            }
        }
        if (sector == null || sector.getStarSystems() == null) {
            return new Vector2f(baseX, baseY);
        }
        Vector2f candidate = new Vector2f(baseX, baseY);
        if (isClearOfSystems(sector, candidate)) {
            return candidate;
        }
        for (int ring = 1; ring <= 12; ring++) {
            float radius = ring * 1000f;
            for (int step = 0; step < 12; step++) {
                double angle = Math.toRadians(step * 30.0);
                Vector2f test = new Vector2f(
                        baseX + (float) (Math.cos(angle) * radius),
                        baseY + (float) (Math.sin(angle) * radius)
                );
                if (isClearOfSystems(sector, test)) {
                    return test;
                }
            }
        }
        return candidate;
    }

    private static boolean isClearOfSystems(SectorAPI sector, Vector2f pos) {
        for (StarSystemAPI other : sector.getStarSystems()) {
            if (other == null || other.getLocation() == null || "Tichel".equals(other.getId())) continue;
            if (Misc.getDistance(pos, other.getLocation()) < MIN_SYSTEM_SEPARATION) {
                return false;
            }
            // Account for Karic's post-load (-3000, -3000) relocation in MagellanModPlusPlugin
            if ("Karic".equals(other.getId()) || "Karic".equals(other.getBaseName())) {
                Vector2f relocated = new Vector2f(other.getLocation().x - 3000f, other.getLocation().y - 3000f);
                if (Misc.getDistance(pos, relocated) < MIN_SYSTEM_SEPARATION) {
                    return false;
                }
            }
        }
        return true;
    }

    public void generate(SectorAPI sector) {
        Vector2f loc = pickNonOverlappingLocation(sector);
        StarSystemAPI system = sector.createStarSystem("Tichel");
        system.getLocation().set(loc.x, loc.y);
        system.setBackgroundTextureFilename("graphics/backgrounds/background4.jpg");
        
        PlanetAPI star = system.initStar("tichel_star", "star_yellow", 600f, loc.x, loc.y, 400f);
        system.setLightColor(new Color(255, 240, 200));
        
        // Add Terran Planet for the TMC Headquarters
        PlanetAPI tichelPrime = system.addPlanet("tichel_prime", star, "Tichel Prime", "terran", 240f, 180f, 2000f, 150f);
        tichelPrime.setCustomDescriptionId("magellan_tichel_prime");
        
        // Generate TMC Market with Mercantile conditions and industries
        MarketAPI tichelMarket = AddMarketplace.addMarketplace(
            "magellan_yellowtail", 
            tichelPrime, 
            null, 
            "Tichel Prime", 
            6, 
            new ArrayList<String>(Arrays.asList("habitable", "mild_climate", "organics_abundant", "ore_rich", "free_market", "trade_center", "population_6")), 
            new ArrayList<String>(Arrays.asList("population", "megaport", "waystation", "commerce", "mining", "refining", "militarybase", "starfortress_mid")), 
            new ArrayList<String>(Arrays.asList("open_market", "black_market", "generic_military", "magellan_yellowtail_market", "storage")), 
            0.2f
        );
        
        // Add a gas giant for volatiles extraction
        PlanetAPI tichelSecundus = system.addPlanet("tichel_secundus", star, "Tichel Secundus", "gas_giant", 120f, 350f, 3800f, 300f);
        tichelSecundus.setCustomDescriptionId("magellan_tichel_secundus");
        MarketAPI secundusMarket = AddMarketplace.addMarketplace(
            "magellan_yellowtail", 
            tichelSecundus, 
            null, 
            "Tichel Secundus", 
            4, 
            new ArrayList<String>(Arrays.asList("volatiles_plentiful", "high_gravity", "population_4")), 
            new ArrayList<String>(Arrays.asList("population", "spaceport", "mining", "patrolhq", "battlestation")), 
            new ArrayList<String>(Arrays.asList("open_market", "black_market", "storage")), 
            0.2f
        );
        
        system.autogenerateHyperspaceJumpPoints(true, true);
        cleanup(system);
        
        system.addTag("theme_core");
        system.addTag("theme_core_populated");
    }

    private void cleanup(StarSystemAPI system) {
        if (Misc.getHyperspaceTerrain() == null || !(Misc.getHyperspaceTerrain().getPlugin() instanceof HyperspaceTerrainPlugin)) {
            return;
        }
        HyperspaceTerrainPlugin plugin = (HyperspaceTerrainPlugin) Misc.getHyperspaceTerrain().getPlugin();
        NebulaEditor editor = new NebulaEditor((BaseTiledTerrain) plugin);
        float minRadius = plugin.getTileSize() * 2.0f;
        float radius = system.getMaxRadiusInHyperspace();
        editor.clearArc(system.getLocation().x, system.getLocation().y, 0.0f, radius + minRadius * 0.5f, 0.0f, 360.0f);
        editor.clearArc(system.getLocation().x, system.getLocation().y, 0.0f, radius + minRadius, 0.0f, 360.0f, 0.25f);
    }
}
