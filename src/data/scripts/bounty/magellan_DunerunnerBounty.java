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
import com.fs.starfarer.api.impl.campaign.ids.Commodities;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.intel.BaseIntelPlugin;
import com.fs.starfarer.api.ui.SectorMapAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;

import java.util.List;
import java.util.Map;
import java.util.Set;

public class magellan_DunerunnerBounty extends BaseIntelPlugin implements PortsideBarEvent, FleetEventListener {
    
    protected CampaignFleetAPI targetFleet;
    protected SectorEntityToken hideout;
    protected boolean isAccepted = false;
    protected boolean isDone = false;
    protected MarketAPI eventMarket;

    public magellan_DunerunnerBounty() {}

    // --- BAR EVENT METHODS ---

    @Override
    public boolean shouldShowAtMarket(MarketAPI market) {
        if (market == null || "pirates".equals(market.getFactionId())) return false;
        if (market.getSize() < 3) return false;
        if (Global.getSector() == null || Global.getSector().getPlayerPerson() == null
                || Global.getSector().getPlayerPerson().getStats() == null
                || Global.getSector().getPlayerPerson().getStats().getLevel() < 8) return false;
        if (Global.getSector().getMemoryWithoutUpdate() == null) return false;
        if (magellan_BountyUtils.isAnyMemoryFlagTrue(
                "magellan_dunerunner_done", "$magellan_dunerunner_done",
                "$dunerunner", "$dunerunner_succeeded")) return false;
        if (Global.getSector().getIntelManager() != null && Global.getSector().getIntelManager().hasIntelOfClass(magellan_DunerunnerBounty.class)) return false;
        return !isAccepted && !isDone;
    }

    @Override
    public void addPromptAndOption(InteractionDialogAPI dialog, Map<String, MemoryAPI> memoryMap) {
        dialog.getTextPanel().addPara("Under a sputtering recessed tube light, an operative in a dust-scoured canvas coat sits alone in the corner booth. A low-profile tactical dataslate lies face down beside an unlabelled flask of dark synth-liquor. Their eyes track your movement across the crowded bar floor.");
        dialog.getOptionPanel().addOption("Approach the contractor in the shadows", this);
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
        
        dialog.getTextPanel().addPara("The operative gives a sharp, subtle nod, gesturing toward the empty booth opposite them. The faint high-frequency hum of an active audio dampener clipped to their belt confirms this isn't casual tavern chatter.");
        dialog.getTextPanel().addPara("\"Sit, Captain. Keep your voice low and your hands where I can see them.\" They push the flask aside. \"I represent the Association of Interstellar Mercenaries. AIM has taken on a high-priority liquidation contract regarding a rogue Dunerunner salvage detail.\"");
        dialog.getTextPanel().addPara("\"The crew was contracted to escort an expedition into deep-fringe ruins. Instead, they murdered their corporate survey team, looted the primary cache, and vanished into the black. AIM has authorized 90,000 credits for the total destruction of this flotilla.\"");
        dialog.getTextPanel().addPara("They tap the dataslate, displaying intercepted telemetry. \"Signal analysis confirms they're still hauling their stolen expedition cargo—high-grade survey data, a Gamma AI core, and luxury goods. Obliterate their flagship, and AIM will look the other way while you claim the salvage.\"");
        
        hideout = magellan_BountyUtils.pickSafeHideout();

        dialog.getOptionPanel().addOption("\"Send me their vector.\" (Accept - 90,000 credits + expedition salvage)", "ACCEPT");
        dialog.getOptionPanel().addOption("\"I don't get involved in merc guild feuds.\" (Decline)", "DECLINE");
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
                dialog.getTextPanel().addPara("The agent's scarred features relax into a faint, grim smirk. \"Coordinates transferred. Their flagship is the Corvo—a modified patrol destroyer packed with scavenged ballistics. Expect desperate, ruthless brawlers.\" They pocket the slate and rise. \"Leave no survivors, Captain. AIM expects clean work.\"");
            } else {
                dialog.getTextPanel().addPara("The operative frowns as the dataslate blinks red. \"Signal lost—their transponder went cold before I could lock the vector. Contract's off for now, Captain.\"");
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

    // --- INTEL METHODS ---
    
    protected boolean spawnFleet() {
        if (hideout == null || hideout.getLocation() == null || hideout.getContainingLocation() == null) return false;
        org.lwjgl.util.vector.Vector2f spawnPos = magellan_BountyUtils.computeSafeSpawnLocation(hideout);
        if (spawnPos == null) return false;
        FleetParamsV3 params = new FleetParamsV3(
            null, 
            hideout.getLocationInHyperspace(), 
            "independent", 
            1.2f, 
            "patrolMedium", 
            120f, 
            0f, 0f, 0f, 0f, 0f, 0f
        );
        params.forceAllowPhaseShipsEtc = true;
        targetFleet = FleetFactoryV3.createFleet(params);
        if (targetFleet == null || targetFleet.getFleetData() == null) return false;
        targetFleet.setName("Dishonored Dunerunners");
        targetFleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_MAKE_HOSTILE, true);
        Misc.makeLowRepImpact(targetFleet, "magellan_bounty");
        targetFleet.getFleetData().addFleetMember("magellan_patroldestroyer_smuggler_attack");
        if (!targetFleet.getFleetData().getMembersListCopy().isEmpty()) {
            targetFleet.getFleetData().getMembersListCopy().get(targetFleet.getFleetData().getMembersListCopy().size() - 1).setShipName("Corvo");
            targetFleet.getFleetData().setFlagship(targetFleet.getFleetData().getMembersListCopy().get(targetFleet.getFleetData().getMembersListCopy().size() - 1));
        }
        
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
                Global.getSector().getMemoryWithoutUpdate().set("$magellan_dunerunner_done", true);
            }
            if (Global.getSector() != null && Global.getSector().getPlayerFleet() != null && Global.getSector().getPlayerFleet().getCargo() != null) {
                Global.getSector().getPlayerFleet().getCargo().getCredits().add(90000f);
                Global.getSector().getPlayerFleet().getCargo().addCommodity(Commodities.GAMMA_CORE, 1);
                Global.getSector().getPlayerFleet().getCargo().addCommodity(Commodities.SURVEY_DATA_4, 2);
                Global.getSector().getPlayerFleet().getCargo().addCommodity(Commodities.SURVEY_DATA_5, 1);
                Global.getSector().getPlayerFleet().getCargo().addCommodity(Commodities.LUXURY_GOODS, 150);
            }
            if (Global.getSector() != null && Global.getSector().getCampaignUI() != null) {
                Global.getSector().getCampaignUI().addMessage("Dunerunner Bounty Completed! The Corvo was shattered in the void. Received 90,000 credits, a Gamma Core, high-grade survey data, and seized luxury goods.");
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
        return "Bounty: Death of a Dunerunner";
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
        info.addPara("The Association of Interstellar Mercenaries (AIM) has posted a kill contract on a mutinous Dunerunner salvage detail. After betraying and slaughtering their corporate expedition team, the rogue scavengers fled into deep space with stolen survey data, a Gamma Core, and high-value expedition cargo.", 10f);
        info.addPara("Reward: 90,000 credits, recovered survey data, a Gamma Core, and full salvage rights.", 10f);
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
    /**
     * --- PortsideBarEvent INTERFACE STUBS ---
     */
    @Override public String getBarEventId() { return "magellan_dunerunner_bounty"; }
    @Override public void wasShownAtMarket(MarketAPI market) {}
    @Override public boolean shouldRemoveEvent() {
        return isAccepted || isDone || magellan_BountyUtils.isAnyMemoryFlagTrue(
                "$magellan_dunerunner_done", "magellan_dunerunner_done", "$dunerunner", "$dunerunner_succeeded");
    }
    @Override public boolean endWithContinue() { return false; }
}
