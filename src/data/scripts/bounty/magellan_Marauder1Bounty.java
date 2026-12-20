package data.scripts.bounty;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.intel.bar.PortsideBarEvent;
import com.fs.starfarer.api.campaign.listeners.FleetEventListener;
import com.fs.starfarer.api.campaign.CampaignEventListener.FleetDespawnReason;
import com.fs.starfarer.api.impl.campaign.fleets.FleetFactoryV3;
import com.fs.starfarer.api.impl.campaign.fleets.FleetParamsV3;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.intel.BaseIntelPlugin;
import com.fs.starfarer.api.ui.SectorMapAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;

import java.util.List;
import java.util.Map;
import java.util.Set;

public class magellan_Marauder1Bounty extends BaseIntelPlugin implements PortsideBarEvent, FleetEventListener {
    
    protected CampaignFleetAPI targetFleet;
    protected SectorEntityToken hideout;
    protected boolean isAccepted = false;
    protected boolean isDone = false;
    protected MarketAPI eventMarket;
    protected int REWARD = 100000;

    public magellan_Marauder1Bounty() {}

    @Override
    public boolean shouldShowAtMarket(MarketAPI market) {
        if (market == null) return false;
        String factionId = market.getFactionId();
        if (!"magellan_protectorate".equals(factionId) && !"independent".equals(factionId)) return false;
        if (market.getSize() < 3) return false;
        if (Global.getSector() == null || Global.getSector().getPlayerPerson() == null
                || Global.getSector().getPlayerPerson().getStats() == null
                || Global.getSector().getPlayerPerson().getStats().getLevel() < 5) return false;
        if (Global.getSector().getMemoryWithoutUpdate() == null) return false;
        if (magellan_BountyUtils.isAnyMemoryFlagTrue(
                "magellan_marauder1_done", "$magellan_marauder1_done",
                "$marauder_1", "$marauder_1_succeeded")) return false;
        if (Global.getSector().getIntelManager() != null && Global.getSector().getIntelManager().hasIntelOfClass(magellan_Marauder1Bounty.class)) return false;
        return !isAccepted && !isDone;
    }

    @Override
    public void addPromptAndOption(InteractionDialogAPI dialog, Map<String, MemoryAPI> memoryMap) {
        dialog.getTextPanel().addPara("Through the blue-tinged haze and drone of the concourse bar, an officer in a charcoal Blackcollar Regiment service coat catches your eye. His posture is rigid, his gaze sharp and evaluating. He gives a precise, measured nod toward a secluded booth shrouded by an acoustic partition.");
        dialog.getOptionPanel().addOption("Slide into the booth across from the officer", this);
    }

    protected boolean dialogFinished = false;
    protected boolean playerEngaged = false;

    @Override
    public void init(InteractionDialogAPI dialog, Map<String, MemoryAPI> memoryMap) {
        dialogFinished = false;
        if (dialog != null && dialog.getOptionPanel() != null) {
            dialog.getOptionPanel().clearOptions();
        }
        if (dialog != null && dialog.getInteractionTarget() != null) {
            this.eventMarket = dialog.getInteractionTarget().getMarket();
        }
        
        dialog.getTextPanel().addPara("\"Captain,\" he says, his voice low, clipped, and carrying the austere cadence of a veteran shock-trooper. \"Commander Morik Kiderra, Blackcollar Regiment. Let us forego preliminaries—I have an operational contingency requiring an unaligned contractor. An operator with zero footprint in the Protectorate chain of command.\"");
        dialog.getTextPanel().addPara("He slides a military-spec slate across the scarred tabletop. The display flickers with tactical telemetry, convoy casualty manifests, and low-orbit recon stills of an aggressively modified carrier.");
        dialog.getTextPanel().addPara("\"A splinter cell of disciplined marauders has been striking our logistical corridors along the Rimward periphery with ruthless precision. Our analysts have traced their strike group back to a heavily refitted carrier—designated the Kaplan. Fleet Command is bound by political red tape and jurisdictional friction. Unofficially?\" He taps the slate with an armored knuckle. \"I have " + Misc.getWithDGS(REWARD) + " credits and heavy armaments for whoever forces that carrier out of action.\"");
        
        hideout = magellan_BountyUtils.pickSafeHideout();

        dialog.getOptionPanel().addOption("\"Consider the contract accepted.\" (Accept - " + Misc.getWithDGS(REWARD) + " credits)", "ACCEPT");
        dialog.getOptionPanel().addOption("\"Not my theater of war.\" (Decline)", "DECLINE");
    }

    @Override
    public void optionSelected(String optionText, Object optionData) {
        InteractionDialogAPI dialog = (Global.getSector() != null && Global.getSector().getCampaignUI() != null)
                ? Global.getSector().getCampaignUI().getCurrentInteractionDialog() : null;
        if (dialog == null) return;
        if ("ACCEPT".equals(optionData)) {
            if (spawnFleet()) {
                isAccepted = true;
                if (Global.getSector() != null && Global.getSector().getIntelManager() != null) {
                    Global.getSector().getIntelManager().addIntel(this);
                }
                dialog.getTextPanel().addPara("Kiderra nods with austere satisfaction. \"Good. Tactical coordinates have been beamed to your ship's secure log. Recon reports they are field-testing an experimental Ace Gunship chassis alongside pirate escorts, so hit them with overwhelming firepower. This operation cannot be traced back to the Regiment.\" He rises, adjusts his coat, and disappears into the concourse with silent, military discipline.");
            } else {
                dialog.getTextPanel().addPara("Kiderra scowls as his slate loses lock. \"Recon just reported the target broke orbit before we could fix a burn vector. Stand down for now, Captain.\"");
            }
            dialog.getOptionPanel().clearOptions();
            dialog.getOptionPanel().addOption("Leave", "LEAVE");
        } else {
            dialogFinished = true;
        }
    }

    @Override
    public void advance(float amount) {}
    @Override
    public boolean isDialogFinished() { return dialogFinished; }
    @Override
    public boolean isAlwaysShow() { return false; }
    
    protected boolean spawnFleet() {
        if (hideout == null || hideout.getLocation() == null || hideout.getContainingLocation() == null) return false;
        org.lwjgl.util.vector.Vector2f spawnPos = magellan_BountyUtils.computeSafeSpawnLocation(hideout);
        if (spawnPos == null) return false;
        FleetParamsV3 params = new FleetParamsV3(
            null, 
            hideout.getLocationInHyperspace(), 
            "pirates", 
            1.5f, 
            "patrolMedium", 
            75f, 
            0f, 0f, 0f, 0f, 0f, 0f
        );
        params.forceAllowPhaseShipsEtc = true;
        params.officerNumberBonus = 2;
        targetFleet = FleetFactoryV3.createFleet(params);
        if (targetFleet == null || targetFleet.getFleetData() == null) return false;
        targetFleet.setName("Marauder Stragglers");
        targetFleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_MAKE_HOSTILE, true);
        Misc.makeLowRepImpact(targetFleet, "magellan_bounty");
        targetFleet.getFleetData().addFleetMember("magellan_carrier_marauder_custom");
        if (!targetFleet.getFleetData().getMembersListCopy().isEmpty()) {
            com.fs.starfarer.api.fleet.FleetMemberAPI flagship = targetFleet.getFleetData().getMembersListCopy().get(targetFleet.getFleetData().getMembersListCopy().size() - 1);
            flagship.setShipName("Kaplan");
            if (flagship.getVariant() != null) {
                com.fs.starfarer.api.combat.ShipVariantAPI unboardableVariant = flagship.getVariant().clone();
                unboardableVariant.addTag(Tags.VARIANT_UNBOARDABLE);
                flagship.setVariant(unboardableVariant, false, false);
            }
            targetFleet.getFleetData().setFlagship(flagship);
        }
        
        targetFleet.getFleetData().addFleetMember("magellan_herdcarrier_std");
        targetFleet.getFleetData().addFleetMember("magellan_linedestroyer_theherd_support");
        targetFleet.getFleetData().addFleetMember("magellan_linedestroyer_theherd_fighter");
        targetFleet.getFleetData().addFleetMember("magellan_ltfreight_theherd_std");
        targetFleet.getFleetData().addFleetMember("magellan_skiff_theherd_std");
        targetFleet.getFleetData().addFleetMember("magellan_skiff_theherd_std");
        targetFleet.getFleetData().addFleetMember("magellan_skiff_theherd_std");
        targetFleet.getFleetData().addFleetMember("magellan_missilefrigate_theherd_std");
        targetFleet.getFleetData().addFleetMember("magellan_supportfrigate_pirate_std");
        targetFleet.getFleetData().addFleetMember("magellan_supportfrigate_pirate_std");
        
        SectorEntityToken orbitAnchor = magellan_BountyUtils.getSafeOrbitAnchor(hideout, spawnPos);
        hideout = orbitAnchor;
        hideout.getContainingLocation().addEntity(targetFleet);
        targetFleet.setLocation(spawnPos.x, spawnPos.y);
        targetFleet.addAssignment(FleetAssignment.ORBIT_PASSIVE, orbitAnchor, 1000f);
        
        playerEngaged = false;
        targetFleet.addEventListener(this);
        return true;
    }

    @Override
    public void reportFleetDespawnedToListener(CampaignFleetAPI fleet, FleetDespawnReason reason, Object param) {
        if (isDone) return;
        boolean playerResponsible = magellan_BountyUtils.isPlayerResponsibleForDespawn(fleet, param, playerEngaged);
        if (reason == FleetDespawnReason.DESTROYED_BY_BATTLE && playerResponsible) {
            isDone = true;
            if (Global.getSector() != null && Global.getSector().getMemoryWithoutUpdate() != null) {
                Global.getSector().getMemoryWithoutUpdate().set("$magellan_marauder1_done", true);
            }
            if (Global.getSector() != null && Global.getSector().getPlayerFleet() != null && Global.getSector().getPlayerFleet().getCargo() != null) {
                Global.getSector().getPlayerFleet().getCargo().getCredits().add(REWARD);
                Global.getSector().getPlayerFleet().getCargo().addWeapons("magellan_fuelrod_gun", 2);
            }
            if (Global.getSector() != null && Global.getSector().getCampaignUI() != null) {
                Global.getSector().getCampaignUI().addMessage("The Marauders, Part I: The Kaplan took catastrophic structural damage and broke formation into emergency hyperspace. " + Misc.getWithDGS(REWARD) + " credits and salvaged heavy fuel-rod cannons secured.");
            }
            if (Global.getSector() != null && Global.getSector().getIntelManager() != null) {
                Global.getSector().getIntelManager().removeIntel(this);
            }
            if (fleet != null) {
                fleet.removeEventListener(this);
            }
        } else {
            isDone = true;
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
        return "Bounty: The Marauders, Part I";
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
        info.addPara("Commander Morik Kiderra of the Blackcollar Regiment has issued a clandestine, off-the-books contract on a heavily armed marauder splinter group terrorizing Protectorate supply lines. The raiders operate under the command of the Kaplan, an Edger-class carrier field-testing advanced Ace Gunship prototypes.", 10f);
        info.addPara("Reward: " + Misc.getWithDGS(REWARD) + " credits and salvaged heavy weaponry.", 10f);
        info.addPara("Last known position: " + locName, 10f);
    }

    @Override
    public String getIcon() {
        return Global.getSettings().getSpriteName("intel", "system_bounty");
    }

    @Override
    public SectorEntityToken getMapLocation(SectorMapAPI map) {
        return hideout;
    }

    @Override
    public Set<String> getIntelTags(SectorMapAPI map) {
        Set<String> tags = super.getIntelTags(map);
        tags.add(Tags.INTEL_BOUNTY);
        tags.add(Tags.INTEL_MISSIONS);
        tags.add(Tags.INTEL_ACCEPTED);
        return tags;
    }
    @Override public String getBarEventId() { return "magellan_marauder1_bounty"; }
    @Override public void wasShownAtMarket(MarketAPI market) {}
    @Override public boolean shouldRemoveEvent() {
        return isAccepted || isDone || magellan_BountyUtils.isAnyMemoryFlagTrue(
                "$magellan_marauder1_done", "magellan_marauder1_done", "$marauder_1", "$marauder_1_succeeded");
    }
    @Override public boolean endWithContinue() { return false; }
}
