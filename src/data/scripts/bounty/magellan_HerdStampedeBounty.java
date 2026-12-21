package data.scripts.bounty;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.campaign.listeners.FleetEventListener;
import com.fs.starfarer.api.impl.campaign.fleets.FleetFactoryV3;
import com.fs.starfarer.api.impl.campaign.fleets.FleetParamsV3;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.ids.Terrain;
import com.fs.starfarer.api.impl.campaign.intel.BaseIntelPlugin;
import com.fs.starfarer.api.impl.campaign.DerelictShipEntityPlugin;
import com.fs.starfarer.api.impl.campaign.procgen.themes.BaseThemeGenerator;
import com.fs.starfarer.api.impl.campaign.procgen.themes.SalvageSpecialAssigner;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.special.ShipRecoverySpecial;
import com.fs.starfarer.api.impl.campaign.terrain.DebrisFieldTerrainPlugin;
import com.fs.starfarer.api.ui.SectorMapAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.campaign.CampaignEventListener.FleetDespawnReason;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class magellan_HerdStampedeBounty extends BaseIntelPlugin implements FleetEventListener {
    
    protected CampaignFleetAPI targetFleet;
    protected List<CampaignFleetAPI> escortFleets = new ArrayList<>();
    protected SectorEntityToken hideout;
    protected boolean isDone = false;
    protected boolean playerEngaged = false;
    protected SectorEntityToken debrisField;
    protected SectorEntityToken derelict;
    protected int REWARD = 150000;

    public magellan_HerdStampedeBounty() {
        hideout = magellan_BountyUtils.pickSafeHideout();
    }

    public boolean startEvent() {
        if (hideout == null || hideout.getContainingLocation() == null || hideout.getLocation() == null) return false;
        LocationAPI loc = hideout.getContainingLocation();
        Vector2f spawnPos = magellan_BountyUtils.computeSafeSpawnLocation(hideout);
        if (spawnPos == null) return false;

        // Spawn Main Fleet first to ensure spawn succeeds before adding entities/intel
        Vector2f locInHyper = hideout.getLocationInHyperspace();
        FleetParamsV3 paramsLarge = new FleetParamsV3(
            null, 
            locInHyper, 
            "magellan_theherd", 
            1.25f, 
            "scavengerLarge", 
            120f, 
            0f, 0f, 0f, 0f, 0f, 0f
        );
        paramsLarge.forceAllowPhaseShipsEtc = true;
        targetFleet = FleetFactoryV3.createFleet(paramsLarge);
        if (targetFleet == null || targetFleet.getFleetData() == null) {
            return false;
        }

        DerelictShipEntityPlugin.DerelictShipData wreckData = new DerelictShipEntityPlugin.DerelictShipData(
                new ShipRecoverySpecial.PerShipData("onslaught_xiv_Elite", ShipRecoverySpecial.ShipCondition.BATTERED), false);
        derelict = BaseThemeGenerator.addSalvageEntity(loc, "wreck", Factions.NEUTRAL, wreckData);
        if (derelict != null) {
            derelict.setLocation(spawnPos.x, spawnPos.y);
            boolean badCondition = Misc.isExtended() && Global.getSettings() != null
                    && Global.getSettings().getBoolean("ext_reduceDerelictQuality");
            SalvageSpecialAssigner.ShipRecoverySpecialCreator creator =
                    new SalvageSpecialAssigner.ShipRecoverySpecialCreator(null, 0, 0, badCondition, null, null);
            Misc.setSalvageSpecial(derelict, creator.createSpecial(derelict, null));
        }

        // Spawn Debris Field (Rule: Must name dynamically generated terrain)
        DebrisFieldTerrainPlugin.DebrisFieldParams params = new DebrisFieldTerrainPlugin.DebrisFieldParams(
            800f, 1.5f, 1000f, 0f
        );
        params.source = DebrisFieldTerrainPlugin.DebrisFieldSource.MIXED;
        debrisField = loc.addTerrain(Terrain.DEBRIS_FIELD, params);
        if (debrisField != null) {
            debrisField.setName("Massive Debris Field");
            debrisField.setLocation(spawnPos.x, spawnPos.y);
        }

        targetFleet.setName("Herd Stampede Vanguard");
        targetFleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_MAKE_HOSTILE, true);
        Misc.makeLowRepImpact(targetFleet, "magellan_bounty");
        targetFleet.getFleetData().addFleetMember("magellan_herdcarrier_std");
        if (!targetFleet.getFleetData().getMembersListCopy().isEmpty()) {
            targetFleet.getFleetData().setFlagship(targetFleet.getFleetData().getMembersListCopy().get(targetFleet.getFleetData().getMembersListCopy().size() - 1));
        }
        loc.addEntity(targetFleet);
        targetFleet.setLocation(spawnPos.x, spawnPos.y);
        SectorEntityToken orbitAnchor = derelict != null ? derelict : magellan_BountyUtils.getSafeOrbitAnchor(hideout, spawnPos);
        hideout = orbitAnchor;
        if (orbitAnchor != null) {
            targetFleet.addAssignment(FleetAssignment.ORBIT_PASSIVE, orbitAnchor, 1000f);
        }
        playerEngaged = false;
        targetFleet.addEventListener(this);

        // Spawn Escorts
        if (escortFleets == null) {
            escortFleets = new ArrayList<>();
        }
        for (int i = 0; i < 2; i++) {
            FleetParamsV3 paramsMed = new FleetParamsV3(
                null, 
                locInHyper, 
                "magellan_theherd", 
                1.0f, 
                "scavengerMedium", 
                60f, 
                0f, 0f, 0f, 0f, 0f, 0f
            );
            paramsMed.forceAllowPhaseShipsEtc = true;
            CampaignFleetAPI escort = FleetFactoryV3.createFleet(paramsMed);
            if (escort != null) {
                escort.setName("Herd Escort Flotilla");
                escort.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_MAKE_HOSTILE, true);
                Misc.makeLowRepImpact(escort, "magellan_bounty");
                loc.addEntity(escort);
                escort.setLocation(spawnPos.x, spawnPos.y);
                escort.addAssignment(FleetAssignment.ORBIT_PASSIVE, targetFleet, 1000f);
                escortFleets.add(escort);
            }
        }

        if (Global.getSector() != null && Global.getSector().getIntelManager() != null) {
            Global.getSector().getIntelManager().addIntel(this);
        }
        return true;
    }

    protected void cleanupEscorts() {
        if (escortFleets == null) return;
        for (CampaignFleetAPI escort : escortFleets) {
            if (escort != null && escort.isAlive() && !escort.isDespawning()) {
                if (escort.isInCurrentLocation() && escort.isVisibleToPlayerFleet()) {
                    escort.clearAssignments();
                    escort.addAssignment(FleetAssignment.GO_TO_LOCATION_AND_DESPAWN, escort, 3f, "retreating from the system");
                } else {
                    escort.despawn();
                }
            }
        }
        escortFleets.clear();
    }

    @Override
    public void reportFleetDespawnedToListener(CampaignFleetAPI fleet, FleetDespawnReason reason, Object param) {
        if (isDone) return;
        boolean playerResponsible = magellan_BountyUtils.isPlayerResponsibleForDespawn(fleet, param, playerEngaged);
        if (reason == FleetDespawnReason.DESTROYED_BY_BATTLE && playerResponsible) {
            isDone = true;
            if (Global.getSector() != null && Global.getSector().getMemoryWithoutUpdate() != null) {
                Global.getSector().getMemoryWithoutUpdate().set("$magellan_herdstampede_done", true);
            }
            if (Global.getSector() != null && Global.getSector().getPlayerFleet() != null && Global.getSector().getPlayerFleet().getCargo() != null) {
                Global.getSector().getPlayerFleet().getCargo().getCredits().add(REWARD);
            }
            if (Global.getSector() != null && Global.getSector().getCampaignUI() != null) {
                Global.getSector().getCampaignUI().addMessage("The Herd Stampede Vanguard has been shattered. Earned " + Misc.getWithDGS(REWARD) + " credits.");
            }
            cleanupEscorts();
            if (Global.getSector() != null && Global.getSector().getIntelManager() != null) {
                Global.getSector().getIntelManager().removeIntel(this);
            }
            if (fleet != null) {
                fleet.removeEventListener(this);
            }
        } else {
            isDone = true;
            cleanupEscorts();
            if (Global.getSector() != null && Global.getSector().getIntelManager() != null) {
                Global.getSector().getIntelManager().removeIntel(this);
            }
            if (fleet != null) {
                fleet.removeEventListener(this);
            }
        }
    }

    @Override
    public boolean shouldRemoveIntel() {
        return super.shouldRemoveIntel() || isDone;
    }

    @Override
    public void reportBattleOccurred(CampaignFleetAPI fleet, CampaignFleetAPI primaryWinner, BattleAPI battle) {
        if (battle != null && battle.isPlayerInvolved() && !battle.onPlayerSide(fleet)) {
            playerEngaged = true;
        }
    }

    @Override
    public String getName() {
        return "Bounty: The Herd Stampede";
    }

    @Override
    public void createIntelInfo(TooltipMakerAPI info, ListInfoMode mode) {
        info.addPara(getName(), Misc.getBasePlayerColor(), 0f);
        String locName = (hideout != null && hideout.getContainingLocation() != null) ? hideout.getContainingLocation().getName() : "deep space";
        info.addPara("Target is in the " + locName + ".", 3f);
    }

    @Override
    public void createSmallDescription(TooltipMakerAPI info, float width, float height) {
        String locName = (hideout != null && hideout.getContainingLocation() != null) ? hideout.getContainingLocation().getName() : "deep space";
        info.addPara("A massive Herd migration has descended upon a battered Domain-era derelict in a fringe system. Three coordinated scavenger fleets are aggressively guarding the salvage.", 10f);
        info.addPara("Reward: " + Misc.getWithDGS(REWARD) + " credits and free salvage rights to the derelict.", 10f);
        info.addPara("Last known position: " + locName, 10f);
    }

    @Override
    public String getIcon() {
        return Global.getSettings().getSpriteName("intel", "system_bounty");
    }

    @Override
    public SectorEntityToken getMapLocation(SectorMapAPI map) {
        return derelict != null ? derelict : hideout;
    }

    @Override
    public Set<String> getIntelTags(SectorMapAPI map) {
        Set<String> tags = super.getIntelTags(map);
        tags.add(Tags.INTEL_BOUNTY);
        tags.add(Tags.INTEL_MISSIONS);
        tags.add(Tags.INTEL_ACCEPTED);
        return tags;
    }
}
