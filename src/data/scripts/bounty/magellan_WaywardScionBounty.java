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
import data.scripts.bounty.rulecmd.magellan_waywardScionQuestComplete;

import java.util.List;
import java.util.Map;
import java.util.Set;

public class magellan_WaywardScionBounty extends BaseIntelPlugin implements PortsideBarEvent, FleetEventListener {
    
    protected CampaignFleetAPI targetFleet;
    protected SectorEntityToken hideout;
    protected boolean isAccepted = false;
    protected boolean isDone = false;
    protected MarketAPI eventMarket;

    public magellan_WaywardScionBounty() {}

    // --- BAR EVENT METHODS ---

    @Override
    public boolean shouldShowAtMarket(MarketAPI market) {
        if (market == null || "pirates".equals(market.getFactionId())) return false;
        if (market.getSize() < 3) return false;
        if (Global.getSector() == null || Global.getSector().getPlayerPerson() == null
                || Global.getSector().getPlayerPerson().getStats() == null
                || Global.getSector().getPlayerPerson().getStats().getLevel() < 10) return false;
        if (Global.getSector().getMemoryWithoutUpdate() == null) return false;
        if (magellan_BountyUtils.isAnyMemoryFlagTrue(
                "magellan_waywardscion_done", "$magellan_waywardscion_done",
                "magellan_waywardScion_done", "$magellan_waywardScion_done",
                "$waywardscion", "$waywardscion_succeeded")) return false;
        if (Global.getSector().getIntelManager() != null && Global.getSector().getIntelManager().hasIntelOfClass(magellan_WaywardScionBounty.class)) return false;
        return !isAccepted && !isDone;
    }

    @Override
    public void addPromptAndOption(InteractionDialogAPI dialog, Map<String, MemoryAPI> memoryMap) {
        dialog.getTextPanel().addPara("A figure in spotless high-collared civilian attire—far too poised, far too clean for the grime of this station concourse—sits alone at a secluded table. Spotless calfskin gloves rest beside an untouched glass of vintage spirit. When your eyes meet, they incline their head with the effortless, chilling poise of old aristocracy.");
        dialog.getOptionPanel().addOption("Approach the aristocratic fixer", this);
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
        
        dialog.getTextPanel().addPara("\"Captain.\" Their voice is silk over tempered titanium. \"I represent the Voscune lineage. You may recognize the name—our family holds preeminent industrial and political holdings within the Protectorate's high council. What I am about to disclose never leaves this booth.\"");
        dialog.getTextPanel().addPara("They slide a gold-trimmed dataslate across the table. The screen resolves into an image of a young man in a customized officer's uniform—handsome, sharp-jawed, fiercely defiant.");
        dialog.getTextPanel().addPara("\"Our youngest scion has abandoned his heritage, defecting to the Leveller insurrection. Worse, he took an elite cadre of sympathizers, a heavily modified prototype destroyer, and classified experimental fighter schematics with him. If he is taken alive and tried by a public tribunal, the political fallout will be catastrophic for the family. We require his... permanent retirement. In deep space. Without witnesses.\"");
        dialog.getTextPanel().addPara("\"Two hundred thousand credits upon confirmed termination. Furthermore, you may claim full salvage rights to his vessel, including the corvette blueprint and whatever prototype strike craft survive the engagement. This conversation never took place.\"");
        
        hideout = magellan_BountyUtils.pickSafeHideout();

        dialog.getOptionPanel().addOption("\"Consider it done.\" (Accept - 200,000 credits + salvage)", "ACCEPT");
        dialog.getOptionPanel().addOption("\"I don't do family business.\" (Decline)", "DECLINE");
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
                dialog.getTextPanel().addPara("The fixer's immaculate composure does not waver, but a glint of cold satisfaction sharpens their gaze. \"His burn vectors are being transmitted to your vessel. He is surrounded by fanatical partisans and stolen naval hardware—he will not yield. Treat him as hostile ordnance.\" They slide their leather gloves on with deliberate, fluid grace. \"Once his transponder goes dark, the transfer will clear anonymously. We will not speak again.\"");
            } else {
                dialog.getTextPanel().addPara("The fixer's expression tightens ever so slightly as the slate blanks. \"It appears the scion's convoy has slipped our telemetry net. Our offer stands suspended until he surfaces again.\"");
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
            "magellan_leveller", 
            1.5f, 
            "patrolMedium", 
            100f, 
            0f, 0f, 0f, 0f, 0f, 0f
        );
        params.forceAllowPhaseShipsEtc = true;
        params.officerNumberBonus = 3;
        targetFleet = FleetFactoryV3.createFleet(params);
        if (targetFleet == null || targetFleet.getFleetData() == null) return false;
        targetFleet.setName("Leveller Defectors");
        targetFleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_MAKE_HOSTILE, true);
        Misc.makeLowRepImpact(targetFleet, "magellan_bounty");
        targetFleet.getFleetData().addFleetMember("magellan_fastdestroyer_leveller_mod_custom");
        if (!targetFleet.getFleetData().getMembersListCopy().isEmpty()) {
            targetFleet.getFleetData().getMembersListCopy().get(targetFleet.getFleetData().getMembersListCopy().size() - 1).setShipName("LVS Rusalka");
            targetFleet.getFleetData().setFlagship(targetFleet.getFleetData().getMembersListCopy().get(targetFleet.getFleetData().getMembersListCopy().size() - 1));
        }

        targetFleet.getFleetData().addFleetMember("magellan_carrier_leveller_mass");
        
        targetFleet.getFleetData().addFleetMember("magellan_patroldestroyer_smuggler_support");
        targetFleet.getFleetData().addFleetMember("magellan_patroldestroyer_smuggler_attack");
        targetFleet.getFleetData().addFleetMember("magellan_cbtfreight_smuggler_attack");
        targetFleet.getFleetData().addFleetMember("magellan_skiff_theherd_std");
        targetFleet.getFleetData().addFleetMember("magellan_skiff_theherd_std");
        targetFleet.getFleetData().addFleetMember("magellan_skiff_theherd_std");
        targetFleet.getFleetData().addFleetMember("magellan_skiff_theherd_std");
        targetFleet.getFleetData().addFleetMember("magellan_supportfrigate_pirate_std");
        targetFleet.getFleetData().addFleetMember("magellan_missilefrigate_theherd_std");
        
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
                Global.getSector().getMemoryWithoutUpdate().set("$magellan_waywardscion_done", true);
                Global.getSector().getMemoryWithoutUpdate().set("$magellan_waywardScion_done", true);
            }
            if (Global.getSector() != null && Global.getSector().getPlayerFleet() != null && Global.getSector().getPlayerFleet().getCargo() != null) {
                Global.getSector().getPlayerFleet().getCargo().getCredits().add(200000f);
                Global.getSector().getPlayerFleet().getCargo().addWeapons("magellan_fuelrod_gun", 2);
                Global.getSector().getPlayerFleet().getCargo().addWeapons("magellan_fuelscatter_flak", 2);
                Global.getSector().getPlayerFleet().getCargo().addFighters("magellan_swarmfighter_wing", 2);
                Global.getSector().getPlayerFleet().getCargo().addFighters("magellan_interceptor_wing", 2);
                Global.getSector().getPlayerFleet().getCargo().addSpecial(new com.fs.starfarer.api.campaign.SpecialItemData("fighter_bp", "magellan_corvette_strikecraft_leveller_wing"), 1);
            }

            magellan_waywardScionQuestComplete.applyPersistentUnlocks(true);

            if (Global.getSector() != null && Global.getSector().getCampaignUI() != null) {
                Global.getSector().getCampaignUI().addMessage("The wayward scion's flotilla has been destroyed. Among the burning wreckage: experimental strike-fighter wings, a Leveller strike corvette blueprint, and salvaged heavy armaments. 200,000 credits transferred anonymously.");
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
        return "Bounty: The Wayward Scion";
    }

    @Override
    public void createIntelInfo(TooltipMakerAPI info, ListInfoMode mode) {
        info.addPara(getName(), Misc.getBasePlayerColor(), 0f);
        String locName = (hideout != null && hideout.getStarSystem() != null) ? hideout.getStarSystem().getName() : "deep space";
        info.addPara("Target is in the " + locName + ".", 3f);
    }

    @Override
    public void createSmallDescription(TooltipMakerAPI info, float width, float height) {
        info.addPara("An aristocratic fixer representing the Voscune family has contracted you for a covert liquidation. The family's youngest heir defected to the Levellers, taking high-tech military hardware, prototype strike fighters, and a heavily modified prototype destroyer. The family requires his permanent elimination in deep space.", 10f);
        info.addPara("Reward: 200,000 credits, salvaged weaponry, fighter prototypes, and a custom corvette blueprint.", 10f);
        String locName = (hideout != null && hideout.getStarSystem() != null) ? hideout.getStarSystem().getName() : "deep space";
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
    @Override public String getBarEventId() { return "magellan_waywardscion_bounty"; }
    @Override public void wasShownAtMarket(MarketAPI market) {}
    @Override public boolean shouldRemoveEvent() {
        return isAccepted || isDone || magellan_BountyUtils.isAnyMemoryFlagTrue(
                "$magellan_waywardscion_done", "magellan_waywardscion_done",
                "$magellan_waywardScion_done", "magellan_waywardScion_done",
                "$waywardscion", "$waywardscion_succeeded");
    }
    @Override public boolean endWithContinue() { return false; }
}
