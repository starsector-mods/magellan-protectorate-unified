package data.scripts;

import java.io.IOException;
import org.json.JSONException;
import org.json.JSONObject;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.comm.IntelInfoPlugin;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import com.fs.starfarer.api.impl.campaign.ids.Industries;
import com.fs.starfarer.api.impl.campaign.procgen.NebulaEditor;
import com.fs.starfarer.api.impl.campaign.shared.SharedData;
import com.fs.starfarer.api.impl.campaign.terrain.HyperspaceTerrainPlugin;
import com.fs.starfarer.api.util.Misc;
import data.scripts.bounty.magellan_BountyUtils;
import data.scripts.bounty.magellan_DunerunnerBarEventCreator;
import data.scripts.bounty.magellan_WaywardScionBarEventCreator;
import data.scripts.bounty.rulecmd.magellan_marauderQuestComplete;
import data.scripts.bounty.rulecmd.magellan_waywardScionQuestComplete;
import com.fs.starfarer.api.impl.campaign.intel.bar.events.BarEventManager;

import data.campaign.fleets.magellan_DisposableLevellerFleetManager;
import data.campaign.fleets.magellan_LevellerInsurgencyManager;
import data.campaign.fleets.magellan_DisposableHerdFleetManager;
import data.campaign.fleets.magellan_NecksnapperManager;
import data.scripts.campaign.intel.magellan_NecksnapperIntel;
import data.hullmods.MagellanBlockedHullmodDisplayScript;
import data.scripts.campaign.intel.magellan_DiscoverEntityListener;
import data.scripts.magellan.listeners.MagellanIndieSubmarketListener;
import data.scripts.magellan.listeners.MagellanReplinkerListener;
import data.scripts.world.MagellanGen;

public class MagellanModPlusPlugin extends BaseModPlugin {
	
	private void setUpPlanets() {
		SectorAPI sector = Global.getSector();
		if (sector.getStarSystem("Khamn") != null) {
			java.util.List<PlanetAPI> planets = sector.getStarSystem("Khamn").getPlanets();
			//ocean
			PlanetAPI annore = null;
			//desert
			PlanetAPI jeshad = null;
			//barren fuel producer
			PlanetAPI pariya = null;
			for (PlanetAPI p : planets) {
				if (p.getId().equals("magellan_planet_annore")) annore = p;
				else if (p.getId().equals("magellan_planet_jeshad")) jeshad = p;
				else if (p.getId().equals("magellan_planet_pariya")) pariya = p;
			}
			if (annore != null && isProtectorateMarket(annore.getMarket())) {
				if (!annore.getMarket().hasIndustry("magellan_startigerhq")) {
					annore.getMarket().addIndustry("magellan_startigerhq");
				}
				if (!annore.getMarket().hasSubmarket("magellan_skytigers_market")) {
					annore.getMarket().addSubmarket("magellan_skytigers_market");
				}
				annore.setInteractionImage("illustrations", "magellan_ocean");
			}
			if (jeshad != null && isProtectorateMarket(jeshad.getMarket())) {
				if (jeshad.getMarket().hasIndustry(Industries.HIGHCOMMAND)) {
					jeshad.getMarket().removeIndustry(Industries.HIGHCOMMAND, null, false);
				}
				if (!jeshad.getMarket().hasIndustry("magellan_fleethq")) {
					jeshad.getMarket().addIndustry("magellan_fleethq");
				}
				if (!jeshad.getMarket().hasSubmarket("magellan_blackcollar_market")) {
					jeshad.getMarket().addSubmarket("magellan_blackcollar_market");
				}
				jeshad.setInteractionImage("illustrations", "magellan_desert");				
			}
			if (pariya != null && isProtectorateMarket(pariya.getMarket())) {
				if (!pariya.getMarket().hasIndustry("magellan_tichelhq")) {
					pariya.getMarket().addIndustry("magellan_tichelhq");
				}
				if (!pariya.getMarket().hasSubmarket("magellan_yellowtail_market")) {
					pariya.getMarket().addSubmarket("magellan_yellowtail_market");
				}
				pariya.setInteractionImage("illustrations", "magellan_refinery");	
			}
		}
		if (sector.getStarSystem("Karic") != null) {
			java.util.List<PlanetAPI> planets = sector.getStarSystem("Karic").getPlanets();
			//tundra volatiles indie
			PlanetAPI valca = null;
			for (PlanetAPI p : planets) {
				if (p.getId().equals("magellan_planet_valca")) valca = p;
			}
			if (valca != null && valca.getMarket() != null) {
				SectorEntityToken valca_bastion = valca.getStarSystem().getEntityById("magellan_valca_orbital");
				if (valca_bastion != null) {
					valca_bastion.setCircularOrbitPointingDown((SectorEntityToken) valca, 180, 300, 50);
				}
			}
			StarSystemAPI karic = sector.getStarSystem("Karic");
			if (!sector.getMemoryWithoutUpdate().is("$magellan_karic_relocated", true)) {
				float dx = -3000f;
				float dy = -3000f;
				float x = karic.getLocation().getX() + dx;
				float y = karic.getLocation().getY() + dy;
				karic.getLocation().set(x, y);
				if (karic.getHyperspaceAnchor() != null && karic.getHyperspaceAnchor().getLocation() != null) {
					karic.getHyperspaceAnchor().getLocation().set(x, y);
				}
				if (sector.getHyperspace() != null) {
					for (SectorEntityToken entity : sector.getHyperspace().getAllEntities()) {
						if (entity instanceof com.fs.starfarer.api.campaign.JumpPointAPI) {
							com.fs.starfarer.api.campaign.JumpPointAPI jp = (com.fs.starfarer.api.campaign.JumpPointAPI) entity;
							boolean linksToKaric = false;
							for (com.fs.starfarer.api.campaign.JumpPointAPI.JumpDestination dest : jp.getDestinations()) {
								if (dest != null && dest.getDestination() != null && dest.getDestination().getContainingLocation() == karic) {
									linksToKaric = true;
									break;
								}
							}
							if (linksToKaric && jp.getLocation() != null) {
								jp.getLocation().set(jp.getLocation().x + dx, jp.getLocation().y + dy);
							}
						}
					}
				}
				
				//get rid of the hyperspace around new location
				if (Misc.getHyperspaceTerrain() != null && Misc.getHyperspaceTerrain().getPlugin() instanceof HyperspaceTerrainPlugin) {
					HyperspaceTerrainPlugin plugin = (HyperspaceTerrainPlugin) Misc.getHyperspaceTerrain().getPlugin();
					NebulaEditor editor = new NebulaEditor(plugin);
					float minRadius = plugin.getTileSize() * 4f;
					float radius = karic.getMaxRadiusInHyperspace() * 1.2f;
					editor.clearArc(karic.getLocation().x, karic.getLocation().y, 0, radius + minRadius * 0.5f, 0, 360f);
					editor.clearArc(karic.getLocation().x, karic.getLocation().y, 0, radius + minRadius, 0, 360f, 0.25f);
				}
				sector.getMemoryWithoutUpdate().set("$magellan_karic_relocated", true);
			}
		}
		MarketAPI ghammol_market = null;
		for (MarketAPI m : sector.getEconomy().getMarketsCopy()) {
			if (m.isHidden()) continue;
			if (m.hasTag("magellan_indiemarket") && ("Ghammol Station").equals(m.getName())) ghammol_market = m;
		}
		if (isLiveColonizedMarket(ghammol_market) && !ghammol_market.hasSubmarket("magellan_leveller_market")) {
			ghammol_market.addSubmarket("magellan_leveller_market");
		}
	}

	private static boolean isLiveColonizedMarket(MarketAPI market) {
		if (market == null) return false;
		if (market.isPlanetConditionMarketOnly()) return false;
		if (market.hasCondition(Conditions.DECIVILIZED) || market.hasCondition("decivilized")) return false;
		return true;
	}

	static boolean isProtectorateMarket(MarketAPI market) {
		return isLiveColonizedMarket(market) && "magellan_protectorate".equals(market.getFactionId());
	}

	private static void ensureProtectoratePersonBounties() {
		if (SharedData.getData() != null && SharedData.getData().getPersonBountyEventData() != null
				&& !SharedData.getData().getPersonBountyEventData().isParticipating("magellan_protectorate")) {
			SharedData.getData().getPersonBountyEventData().addParticipatingFaction("magellan_protectorate");
		}
	}

	private static void syncPersistentQuestUnlocks(SectorAPI sector) {
		if (sector == null || sector.getMemoryWithoutUpdate() == null) return;
		boolean marauderUnlocked = magellan_BountyUtils.isAnyMemoryFlagTrue(
				"$magellan_marauder3_done", "magellan_marauder3_done",
				"$marauder_3_succeeded",
				"$magellan_wasPersonCreated", "magellan_wasPersonCreated");
		magellan_marauderQuestComplete.applyPersistentUnlocks(marauderUnlocked);

		boolean waywardScionUnlocked = magellan_BountyUtils.isAnyMemoryFlagTrue(
				"$magellan_waywardscion_done", "magellan_waywardscion_done",
				"$magellan_waywardScion_done", "magellan_waywardScion_done",
				"$waywardscion_succeeded");
		magellan_waywardScionQuestComplete.applyPersistentUnlocks(waywardScionUnlocked);
	}

	private static <T extends EveryFrameScript> void ensureScriptMemoryKey(SectorAPI sector, Class<T> clazz, String key) {
		if (sector == null || sector.getMemoryWithoutUpdate() == null || sector.getScripts() == null) return;
		for (EveryFrameScript script : sector.getScripts()) {
			if (clazz.isInstance(script)) {
				sector.getMemoryWithoutUpdate().set(key, script);
				return;
			}
		}
	}
	
	public static boolean isExerelin() {
		return Global.getSettings().getModManager().isModEnabled("nexerelin");
	}

	public static boolean isCorvusMode() {
		if (!isExerelin()) return true;
		try {
			Class<?> managerClass = Class.forName("exerelin.campaign.SectorManager");
			Object manager = managerClass.getMethod("getManager").invoke(null);
			if (manager != null) {
				Object result = managerClass.getMethod("isCorvusMode").invoke(manager);
				if (result instanceof Boolean) {
					return (Boolean) result;
				}
			}
		} catch (Exception ignored) {
			// Default to Corvus mode if Nexerelin API is unavailable
		}
		return true;
	}

	@Override
	public void onApplicationLoad() {
		Global.getSettings().getScriptClassLoader();

		(new MagellanModPlugin()).onApplicationLoad();
	}

    @Override
    public void onNewGame() {   
		SectorAPI sector = Global.getSector();
		if (sector == null) return;
		if (isCorvusMode()) {
			(new MagellanGen()).generate(sector);
		} else {
			ensureProtectoratePersonBounties();
			MagellanGen.initFactionRelationships(sector);
		}
		//if lunalib do...
		(new MagellanGen()).procgenColonyWrecks(sector);
		ensureReplinkerListener(sector);
    }

    @Override
	public void onNewGameAfterEconomyLoad() {
		SectorAPI sector = Global.getSector();
		if (sector == null) return;
		setupLevellerFleetManager();
		setupLevellerInsurgencyManager();
		setupHerdFleetManager();
		setupNecksnapperManager();
		setupLogisticsNetwork();
		setUpPlanets();
		addMagellanExileBeaconListener();
		ensureIndieSubmarketListener(sector);
		registerBarEvents();
		MagellanReplinkerListener.initRepToMagellan();
		if (sector.getMemoryWithoutUpdate() != null) {
			sector.getMemoryWithoutUpdate().set("$magellan_finished_setup", true);
		}
	}
    
    @Override
    public void onGameLoad(boolean newGame) {
		SectorAPI sector = Global.getSector();
		if (sector == null) return;
		sector.addTransientScript(new MagellanBlockedHullmodDisplayScript());
		ensureProtectoratePersonBounties();
		(new MagellanGen()).procgenColonyWrecks(sector);
		setupLevellerFleetManager();
		setupLevellerInsurgencyManager();
		setupHerdFleetManager();
		setupNecksnapperManager();
		setupLogisticsNetwork();
		addMagellanExileBeaconListener();
		ensureIndieSubmarketListener(sector);
		registerBarEvents();
		syncPersistentQuestUnlocks(sector);
	
		MagellanReplinkerListener.syncRepToMagellan();
		ensureReplinkerListener(sector);
		if (sector.getMemoryWithoutUpdate() != null && !sector.getMemoryWithoutUpdate().is("$magellan_finished_setup", true)) {
			setUpPlanets();
			sector.getMemoryWithoutUpdate().set("$magellan_finished_setup", true);
		}
    }

	private void ensureReplinkerListener(SectorAPI sector) {
		if (sector == null) return;
		if (sector.getListenerManager() != null) {
			sector.getListenerManager().removeListenerOfClass(MagellanReplinkerListener.class);
			sector.getListenerManager().removeListenerOfClass(data.scripts.plugins.MagellanBountyPlugin.class);
		}
		boolean hasListener = false;
		if (sector.getAllListeners() != null) {
			for (com.fs.starfarer.api.campaign.CampaignEventListener listener : sector.getAllListeners()) {
				if (listener instanceof MagellanReplinkerListener) {
					hasListener = true;
					break;
				}
			}
		}
		if (!hasListener) {
			new MagellanReplinkerListener();
		}
	}
    
	public void addMagellanExileBeaconListener() {
		SectorAPI sector = Global.getSector();
		if (sector == null || sector.getListenerManager() == null) return;
		if (!sector.getListenerManager().hasListenerOfClass(magellan_DiscoverEntityListener.class)) {
			sector.getListenerManager().addListener(new magellan_DiscoverEntityListener()); 
		}
	}

	private void ensureIndieSubmarketListener(SectorAPI sector) {
		if (sector == null) return;
		if (sector.getListenerManager() != null
				&& !sector.getListenerManager().hasListenerOfClass(MagellanIndieSubmarketListener.class)) {
			sector.getListenerManager().addListener(new MagellanIndieSubmarketListener(), true);
		}
		MagellanIndieSubmarketListener.syncAllMarkets();
	}

	private void registerBarEvents() {
		BarEventManager barManager = BarEventManager.getInstance();
		if (barManager == null) return;
		boolean hasModManager = Global.getSettings() != null && Global.getSettings().getModManager() != null;
		boolean magicLibEnabled = hasModManager && Global.getSettings().getModManager().isModEnabled("MagicLib");
		boolean armaaEnabled = hasModManager && Global.getSettings().getModManager().isModEnabled("armaa");
		boolean dmeEnabled = hasModManager && Global.getSettings().getModManager().isModEnabled("istl_dassaultmikoyan");

		// Dunerunner has no optional mod dependencies in magicBounty_data.json
		if (!magicLibEnabled) {
			if (!barManager.hasEventCreator(magellan_DunerunnerBarEventCreator.class)) {
				barManager.addEventCreator(new magellan_DunerunnerBarEventCreator());
			}
		} else if (barManager.getCreators() != null) {
			barManager.getCreators().removeIf(c -> c instanceof magellan_DunerunnerBarEventCreator);
		}

		// Marauder 1-3 in magicBounty_data.json require ArmaA; fall back to Java bar events otherwise
		if (!(magicLibEnabled && armaaEnabled)) {
			if (!barManager.hasEventCreator(data.scripts.bounty.magellan_MarauderBarEventCreator.class)) {
				barManager.addEventCreator(new data.scripts.bounty.magellan_MarauderBarEventCreator());
			}
		} else if (barManager.getCreators() != null) {
			barManager.getCreators().removeIf(c -> c instanceof data.scripts.bounty.magellan_MarauderBarEventCreator);
		}

		// Wayward Scion in magicBounty_data.json requires both DME and ArmaA; fall back to Java bar event otherwise
		if (!(magicLibEnabled && dmeEnabled && armaaEnabled)) {
			if (!barManager.hasEventCreator(magellan_WaywardScionBarEventCreator.class)) {
				barManager.addEventCreator(new magellan_WaywardScionBarEventCreator());
			}
		} else if (barManager.getCreators() != null) {
			barManager.getCreators().removeIf(c -> c instanceof magellan_WaywardScionBarEventCreator);
		}

		if (!barManager.hasEventCreator(data.scripts.bounty.magellan_HerdStampedeBarEventCreator.class)) {
			barManager.addEventCreator(new data.scripts.bounty.magellan_HerdStampedeBarEventCreator());
		}
	}
	
    /**
     * Adds the fleet spawner if and only if it's not already there.
     */
    public void setupLevellerFleetManager() {
        SectorAPI sector = Global.getSector();
        if (sector == null) return;
		if (!sector.hasScript(magellan_DisposableLevellerFleetManager.class)) {
			sector.addScript(new magellan_DisposableLevellerFleetManager());
		}
	}

    public void setupLevellerInsurgencyManager() {
        SectorAPI sector = Global.getSector();
        if (sector == null) return;
		if (!sector.hasScript(magellan_LevellerInsurgencyManager.class)) {
			sector.addScript(new magellan_LevellerInsurgencyManager());
		} else {
			ensureScriptMemoryKey(sector, magellan_LevellerInsurgencyManager.class, magellan_LevellerInsurgencyManager.KEY);
		}
		if (sector.getIntelManager() != null) {
			if (sector.getIntelManager().hasIntelOfClass(data.scripts.campaign.intel.magellan_LevellerInsurgencyIntel.class)) {
				IntelInfoPlugin existing = sector.getIntelManager().getFirstIntel(data.scripts.campaign.intel.magellan_LevellerInsurgencyIntel.class);
				if (existing instanceof data.scripts.campaign.intel.magellan_LevellerInsurgencyIntel) {
					((data.scripts.campaign.intel.magellan_LevellerInsurgencyIntel) existing).ensureInitializedAndRegistered();
				}
				if (existing != null && sector.getMemoryWithoutUpdate() != null) {
					sector.getMemoryWithoutUpdate().set(data.scripts.campaign.intel.magellan_LevellerInsurgencyIntel.INTEL_KEY, existing);
				}
			} else if (magellan_LevellerInsurgencyManager.getRosebriarStation() != null) {
				sector.getIntelManager().addIntel(new data.scripts.campaign.intel.magellan_LevellerInsurgencyIntel());
			}
		}
	}
	
	public void setupHerdFleetManager() {
		SectorAPI sector = Global.getSector();
		if (sector == null) return; 
		if (!sector.hasScript(magellan_DisposableHerdFleetManager.class)) {
			sector.addScript(new magellan_DisposableHerdFleetManager()); 
		} else {
			ensureScriptMemoryKey(sector, magellan_DisposableHerdFleetManager.class, magellan_DisposableHerdFleetManager.KEY);
		}
	}
	public void setupNecksnapperManager() {
		SectorAPI sector = Global.getSector();
		if (sector == null) return;
		if (!sector.hasScript(magellan_NecksnapperManager.class)) {
			sector.addScript(new magellan_NecksnapperManager());
		} else {
			ensureScriptMemoryKey(sector, magellan_NecksnapperManager.class, magellan_NecksnapperManager.MANAGER_KEY);
		}
		if (sector.getIntelManager() != null) {
			if (sector.getIntelManager().hasIntelOfClass(magellan_NecksnapperIntel.class)) {
				IntelInfoPlugin existing = sector.getIntelManager().getFirstIntel(magellan_NecksnapperIntel.class);
				if (existing instanceof magellan_NecksnapperIntel) {
					((magellan_NecksnapperIntel) existing).ensureInitializedAndRegistered();
				}
				if (existing != null && sector.getMemoryWithoutUpdate() != null) {
					sector.getMemoryWithoutUpdate().set(magellan_NecksnapperIntel.INTEL_KEY, existing);
				}
			} else {
				sector.getIntelManager().addIntel(new magellan_NecksnapperIntel());
			}
		}
	}

	public void setupLogisticsNetwork() {
		SectorAPI sector = Global.getSector();
		if (sector == null) return;
		if (!sector.hasScript(data.scripts.magellan_LogisticsNetworkScript.class)) {
			sector.addScript(new data.scripts.magellan_LogisticsNetworkScript());
		}
	}
}
