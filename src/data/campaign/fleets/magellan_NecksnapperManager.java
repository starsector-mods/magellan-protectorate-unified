package data.campaign.fleets;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.impl.campaign.fleets.FleetFactoryV3;
import com.fs.starfarer.api.impl.campaign.fleets.FleetParamsV3;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import org.lwjgl.util.vector.Vector2f;

public class magellan_NecksnapperManager extends BaseCampaignEventListener implements EveryFrameScript {

    public static final String KEY = "$magellan_threat_level";
    public static final String MANAGER_KEY = "$magellan_necksnapper_manager";
    public static final String HUNTER_FLEET_KEY = "$magellan_necksnapper_hunter_fleet";
    public static final String HUNTER_FLEET_STAGE_KEY = "$magellan_necksnapper_fleet_stage";
    public static final String COOLDOWN_KEY = "$magellan_necksnapper_cooldown";
    public static final float PASSIVE_DECAY_PER_DAY = 0.5f;
    
    private float updateTimer = 0f;

    public magellan_NecksnapperManager() {
        super(true); // Registers as persistent CampaignEventListener
        if (Global.getSector() != null && Global.getSector().getMemoryWithoutUpdate() != null) {
            Global.getSector().getMemoryWithoutUpdate().set(MANAGER_KEY, this);
        }
    }

    protected Object readResolve() {
        return this;
    }

    @Override
    public boolean isDone() {
        return false;
    }

    @Override
    public boolean runWhilePaused() {
        return false;
    }

    @Override
    public void advance(float amount) {
        if (Global.getSector() == null || Global.getSector().getClock() == null || Global.getSector().getMemoryWithoutUpdate() == null || Global.getSector().isPaused()) return;
        if (Global.getSector().getMemoryWithoutUpdate().get(MANAGER_KEY) != this) {
            Global.getSector().getMemoryWithoutUpdate().set(MANAGER_KEY, this);
        }
        float days = Global.getSector().getClock().convertToDays(amount);
        
        // Cooldown tick
        float cooldown = Global.getSector().getMemoryWithoutUpdate().getFloat(COOLDOWN_KEY);
        if (cooldown > 0) {
            cooldown -= days;
            if (cooldown <= 0) {
                Global.getSector().getMemoryWithoutUpdate().unset(COOLDOWN_KEY);
            } else {
                Global.getSector().getMemoryWithoutUpdate().set(COOLDOWN_KEY, cooldown);
            }
        }
        
        // Passive threat decay: reduce by PASSIVE_DECAY_PER_DAY/day when idle
        if (cooldown <= 0 && !Global.getSector().getMemoryWithoutUpdate().contains(COOLDOWN_KEY)) {
            Object idleObj = Global.getSector().getMemoryWithoutUpdate().get(HUNTER_FLEET_KEY);
            CampaignFleetAPI idleCheck = (idleObj instanceof CampaignFleetAPI) ? (CampaignFleetAPI) idleObj : null;
            boolean hunterActive = idleCheck != null && idleCheck.isAlive();
            if (!hunterActive) {
                float threat = Global.getSector().getMemoryWithoutUpdate().getFloat(KEY);
                if (threat > 0f) {
                    threat = Math.max(0f, threat - PASSIVE_DECAY_PER_DAY * days);
                    Global.getSector().getMemoryWithoutUpdate().set(KEY, threat);
                }
            }
        }
        
        updateTimer += days;
        if (updateTimer > 1f) {
            updateTimer = 0f;
            checkSpawns();
            
            Object hunterObj = Global.getSector().getMemoryWithoutUpdate().get(HUNTER_FLEET_KEY);
            CampaignFleetAPI hunter = (hunterObj instanceof CampaignFleetAPI) ? (CampaignFleetAPI) hunterObj : null;
            if (hunter != null && hunter.isAlive()) {
                CampaignFleetAPI player = Global.getSector().getPlayerFleet();
                if (player != null && hunter.getAI() != null) {
                    if (hunter.getCurrentAssignment() == null || hunter.getCurrentAssignment().getAssignment() != FleetAssignment.INTERCEPT) {
                        hunter.clearAssignments();
                        hunter.addAssignment(FleetAssignment.INTERCEPT, player, 1000f, "Tracking and intercepting target");
                    }
                }
            }
        }
    }

    private void checkSpawns() {
        if (Global.getSector() == null || Global.getSector().getMemoryWithoutUpdate() == null) return;
        float threat = Global.getSector().getMemoryWithoutUpdate().getFloat(KEY);
        if (threat <= 0) return;
        
        Object hunterObj = Global.getSector().getMemoryWithoutUpdate().get(HUNTER_FLEET_KEY);
        CampaignFleetAPI hunter = (hunterObj instanceof CampaignFleetAPI) ? (CampaignFleetAPI) hunterObj : null;
        if (hunter != null && hunter.isAlive()) return;
        
        if (Global.getSector().getMemoryWithoutUpdate().contains(COOLDOWN_KEY)) return;
        
        int stage = 0;
        if (threat >= 300) stage = 3;
        else if (threat >= 200) stage = 2;
        else if (threat >= 100) stage = 1;
        
        if (stage > 0) {
            spawnHunter(stage);
        }
    }

    private void spawnHunter(int stage) {
        if (Global.getSector() == null) return;
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();
        if (playerFleet == null || playerFleet.getContainingLocation() == null) return;

        // Duplicate spawn guard: search hyperspace and all star systems for an already-existing
        // necksnapper hunter fleet to avoid creating duplicates on save reload.
        LocationAPI hyper = Global.getSector().getHyperspace();
        if (hyper != null && hyper.getFleets() != null) {
            for (CampaignFleetAPI existing : hyper.getFleets()) {
                if (existing != null && existing.isAlive()
                        && existing.getMemoryWithoutUpdate() != null
                        && existing.getMemoryWithoutUpdate().is("$magellan_necksnapper_fleet", true)) {
                    if (Global.getSector().getMemoryWithoutUpdate() != null) {
                        Global.getSector().getMemoryWithoutUpdate().set(HUNTER_FLEET_KEY, existing);
                    }
                    return;
                }
            }
        }

        if (Global.getSector().getStarSystems() != null) {
            for (StarSystemAPI sys : Global.getSector().getStarSystems()) {
                if (sys == null || sys.getFleets() == null) continue;
                for (CampaignFleetAPI existing : sys.getFleets()) {
                    if (existing != null && existing.isAlive()
                            && existing.getMemoryWithoutUpdate() != null
                            && existing.getMemoryWithoutUpdate().is("$magellan_necksnapper_fleet", true)) {
                        // Re-register the existing fleet and bail out
                        if (Global.getSector().getMemoryWithoutUpdate() != null) {
                            Global.getSector().getMemoryWithoutUpdate().set(HUNTER_FLEET_KEY, existing);
                        }
                        return;
                    }
                }
            }
        }

        String factionId = "magellan_startigers";
        float combatPoints = 120f;
        
        if (stage == 2) {
            factionId = "magellan_blackcollar";
            combatPoints = 180f;
        } else if (stage == 3) {
            factionId = "magellan_protectorate";
            combatPoints = 240f;
        }
        
        SectorEntityToken spawnSource = null;
        StarSystemAPI khamn = Global.getSector().getStarSystem("Khamn");
        if (khamn == null) khamn = Global.getSector().getStarSystem("khamn");
        if (khamn != null) {
            if (stage == 1) {
                spawnSource = khamn.getEntityById("magellan_planet_annore");
                if (spawnSource == null) spawnSource = khamn.getEntityById("magellan_annore_orbital");
            } else if (stage == 2) {
                spawnSource = khamn.getEntityById("magellan_sporeship");
                if (spawnSource == null) spawnSource = khamn.getEntityById("magellan_planet_jeshad");
                if (spawnSource == null) spawnSource = khamn.getEntityById("jeshad");
            } else {
                spawnSource = khamn.getEntityById("magellan_planet_jeshad");
                if (spawnSource == null) spawnSource = khamn.getEntityById("jeshad");
            }
            if (spawnSource == null) spawnSource = khamn.getCenter();
        }

        Vector2f spawnLocInHyper = (spawnSource != null) ? spawnSource.getLocationInHyperspace() : playerFleet.getLocationInHyperspace();
        
        FleetParamsV3 params = new FleetParamsV3(
            null,
            spawnLocInHyper,
            factionId,
            1.2f,
            FleetTypes.TASK_FORCE,
            combatPoints,
            0f, 0f, 0f, 0f, 0f, 0f
        );
        params.officerLevelBonus = stage;
        params.officerNumberBonus = stage * 2;
        params.averageSMods = stage == 3 ? 1 : 0;
        
        CampaignFleetAPI hunter = FleetFactoryV3.createFleet(params);
        if (hunter == null) return;
        
        hunter.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_MAKE_ALWAYS_PURSUE, true);
        hunter.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_MAKE_HOSTILE, true);
        hunter.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_MAKE_AGGRESSIVE, true);
        hunter.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_NEVER_AVOID_PLAYER_SLOWLY, true);
        hunter.getMemoryWithoutUpdate().set(MemFlags.FLEET_IGNORES_OTHER_FLEETS, true);
        hunter.getMemoryWithoutUpdate().set("$magellan_necksnapper_fleet", true);
        
        // Mixed fleets logic (Stage 2: 180 + 70 = 250 FP; Stage 3: 240 + 80 + 80 = 400 FP)
        if (stage >= 2) {
            float tigerPoints = (stage == 3) ? 80f : 70f;
            FleetParamsV3 tigerParams = new FleetParamsV3(null, null, "magellan_startigers", 1.1f, FleetTypes.PATROL_MEDIUM, tigerPoints, 0f, 0f, 0f, 0f, 0f, 0f);
            tigerParams.officerLevelBonus = stage;
            tigerParams.officerNumberBonus = stage;
            tigerParams.averageSMods = stage == 3 ? 1 : 0;
            CampaignFleetAPI tigers = FleetFactoryV3.createFleet(tigerParams);
            if (tigers != null) {
                for (FleetMemberAPI member : tigers.getFleetData().getMembersListCopy()) {
                    hunter.getFleetData().addFleetMember(member);
                }
            }
        }
        
        if (stage == 3) {
            FleetParamsV3 collarParams = new FleetParamsV3(null, null, "magellan_blackcollar", 1.1f, FleetTypes.TASK_FORCE, 80f, 0f, 0f, 0f, 0f, 0f, 0f);
            collarParams.officerLevelBonus = stage;
            collarParams.officerNumberBonus = stage;
            collarParams.averageSMods = 1;
            CampaignFleetAPI collars = FleetFactoryV3.createFleet(collarParams);
            if (collars != null) {
                for (FleetMemberAPI member : collars.getFleetData().getMembersListCopy()) {
                    hunter.getFleetData().addFleetMember(member);
                }
            }
        }
        
        if (stage == 3) {
            hunter.setName("Grand Protectorate Retribution Armada");
        } else if (stage == 2) {
            hunter.setName("Blackcollar Decapitation Task Force");
        } else {
            hunter.setName("Magellan Pursuit Squadron");
        }
        hunter.getMemoryWithoutUpdate().set(HUNTER_FLEET_STAGE_KEY, stage);
        hunter.getMemoryWithoutUpdate().set("$magellan_necksnapper_stage", stage);

        hunter.getFleetData().sort();
        
        LocationAPI loc = (spawnSource != null && spawnSource.getContainingLocation() != null)
                ? spawnSource.getContainingLocation()
                : playerFleet.getContainingLocation();
        if (loc == null) return;
        Vector2f spawnPos = (spawnSource != null) ? Misc.getPointAtRadius(spawnSource.getLocation(), 150f) : Misc.getPointAtRadius(playerFleet.getLocation(), 2000f);
        hunter.setLocation(spawnPos.x, spawnPos.y);
        loc.addEntity(hunter);
        
        hunter.clearAssignments();
        hunter.addAssignment(FleetAssignment.INTERCEPT, playerFleet, 1000f, "Tracking and intercepting target");
        
        Global.getSector().getMemoryWithoutUpdate().set(HUNTER_FLEET_KEY, hunter);
    }
    
    private static boolean isMagellanThreatFaction(String factionId) {
        return "magellan_protectorate".equals(factionId)
                || "magellan_yellowtail".equals(factionId)
                || "magellan_blackcollar".equals(factionId)
                || "magellan_startigers".equals(factionId);
    }

    @Override
    public void reportBattleFinished(CampaignFleetAPI primaryWinner, BattleAPI battle) {
        if (battle == null || !battle.isPlayerInvolved()) return;
        if (Global.getSector() == null || Global.getSector().getMemoryWithoutUpdate() == null) return;
        
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();
        boolean playerWon = primaryWinner == playerFleet
                || (battle.getPlayerSide() != null && battle.getPlayerSide().contains(primaryWinner));
        float involvement = battle.getPlayerInvolvementFraction();
        boolean underCooldown = isUnderCooldown();
        
        float threatIncrease = 0f;
        boolean hunterDefeated = false;
        int defeatedStage = 1;
        CampaignFleetAPI defeatedHunterFleet = null;
        
        if (battle.getNonPlayerSideSnapshot() != null) {
            for (CampaignFleetAPI fleet : battle.getNonPlayerSideSnapshot()) {
                if (fleet == null) continue;
                boolean isHunter = fleet.getMemoryWithoutUpdate() != null
                        && fleet.getMemoryWithoutUpdate().is("$magellan_necksnapper_fleet", true);
                if (isHunter) {
                    boolean eliminated = !fleet.isAlive()
                            || fleet.isEmpty()
                            || (fleet.getFleetData() != null && fleet.getFleetData().getMembersListCopy().isEmpty());
                    boolean brokenInDefeat = false;
                    if (!eliminated && playerWon && involvement > 0f && fleet.getFleetData() != null) {
                        java.util.List<FleetMemberAPI> snapshot = fleet.getFleetData().getSnapshot();
                        float snapshotFP = 0f;
                        float lostFP = 0f;
                        FleetMemberAPI snapshotFlagship = null;
                        if (snapshot != null && !snapshot.isEmpty()) {
                            for (FleetMemberAPI m : snapshot) {
                                if (m != null) {
                                    snapshotFP += m.getFleetPointCost();
                                    if (m.isFlagship()) {
                                        snapshotFlagship = m;
                                    }
                                }
                            }
                            java.util.List<FleetMemberAPI> lost = Misc.getSnapshotMembersLost(fleet);
                            if (lost != null) {
                                for (FleetMemberAPI m : lost) {
                                    if (m != null) {
                                        lostFP += m.getFleetPointCost();
                                        if (m == snapshotFlagship || m.isFlagship()) {
                                            brokenInDefeat = true;
                                        }
                                    }
                                }
                            }
                            if (snapshotFP > 0f && lostFP >= snapshotFP * 0.5f) {
                                brokenInDefeat = true;
                            }
                        }
                        if (fleet.getFleetData().getMembersListCopy().size() <= 2 && lostFP > 0f) {
                            brokenInDefeat = true;
                        }
                    }
                    if (eliminated || brokenInDefeat) {
                        hunterDefeated = true;
                        defeatedHunterFleet = fleet;
                        defeatedStage = fleet.getMemoryWithoutUpdate().getInt(HUNTER_FLEET_STAGE_KEY);
                        if (defeatedStage <= 0) {
                            defeatedStage = fleet.getMemoryWithoutUpdate().getInt("$magellan_necksnapper_stage");
                        }
                        if (defeatedStage <= 0) {
                            float currentT = Global.getSector().getMemoryWithoutUpdate().getFloat(KEY);
                            defeatedStage = (currentT >= 300) ? 3 : ((currentT >= 200) ? 2 : 1);
                        }
                    }
                } else if (!underCooldown && involvement > 0f) {
                    if (fleet.getFaction() == null) continue;
                    String faction = fleet.getFaction().getId();
                    if (isMagellanThreatFaction(faction)) {
                        float fpDestroyed = 0f;
                        if (fleet.getFleetData() != null && fleet.getFleetData().getSnapshot() != null) {
                            for (FleetMemberAPI loss : Misc.getSnapshotMembersLost(fleet)) {
                                if (loss != null) {
                                    fpDestroyed += loss.getFleetPointCost();
                                }
                            }
                        }
                        if (fpDestroyed > 0f) {
                            threatIncrease += fpDestroyed * involvement * 0.5f;
                        }
                    }
                }
            }
        }
        
        float threat = Global.getSector().getMemoryWithoutUpdate().getFloat(KEY);
        
        if (hunterDefeated && playerWon && involvement > 0f) {
            grantEscalationRewards(playerFleet, defeatedStage);
            Global.getSector().getMemoryWithoutUpdate().unset(HUNTER_FLEET_KEY);
            if (defeatedHunterFleet != null) {
                if (defeatedHunterFleet.getMemoryWithoutUpdate() != null) {
                    defeatedHunterFleet.getMemoryWithoutUpdate().unset("$magellan_necksnapper_fleet");
                    defeatedHunterFleet.getMemoryWithoutUpdate().unset(MemFlags.MEMORY_KEY_MAKE_ALWAYS_PURSUE);
                    defeatedHunterFleet.getMemoryWithoutUpdate().unset(MemFlags.MEMORY_KEY_MAKE_AGGRESSIVE);
                }
                if (defeatedHunterFleet.isAlive() && !defeatedHunterFleet.isDespawning()) {
                    defeatedHunterFleet.clearAssignments();
                    StarSystemAPI khamn = Global.getSector().getStarSystem("Khamn");
                    if (khamn == null) khamn = Global.getSector().getStarSystem("khamn");
                    SectorEntityToken retreatTarget = (khamn != null && khamn.getCenter() != null)
                            ? khamn.getCenter()
                            : defeatedHunterFleet;
                    defeatedHunterFleet.addAssignment(FleetAssignment.GO_TO_LOCATION_AND_DESPAWN, retreatTarget, 1000f, "Retreating to regroup");
                }
            }
            if (defeatedStage >= 3) {
                Global.getSector().getMemoryWithoutUpdate().set(COOLDOWN_KEY, 180f);
                Global.getSector().getMemoryWithoutUpdate().set(KEY, 0f);
                threatIncrease = 0f;
                underCooldown = true;
            } else if (!underCooldown) {
                threatIncrease += 100f;
            }
        }
        
        if (!underCooldown && threatIncrease > 0f) {
            threat += threatIncrease;
            Global.getSector().getMemoryWithoutUpdate().set("$magellan_necksnapper_discovered", true);
            Global.getSector().getMemoryWithoutUpdate().set(KEY, threat);
        }
    }

    public static void grantEscalationRewards(CampaignFleetAPI playerFleet, int stage) {
        if (playerFleet == null || playerFleet.getCargo() == null) return;
        CargoAPI cargo = playerFleet.getCargo();

        switch (stage) {
            case 3:
                cargo.getCredits().add(200000f);
                cargo.addWeapons("magellan_electrolance_med", 2);
                cargo.addWeapons("magellan_solenoidbattery", 1);
                cargo.addFighters("magellan_mech_wing", 1);
                cargo.addFighters("magellan_mech_breacher_wing", 1);
                cargo.addCommodity(com.fs.starfarer.api.impl.campaign.ids.Commodities.SUPPLIES, 200f);
                cargo.addCommodity(com.fs.starfarer.api.impl.campaign.ids.Commodities.HEAVY_MACHINERY, 100f);
                if (Global.getSector() != null && Global.getSector().getCampaignUI() != null) {
                    Global.getSector().getCampaignUI().addMessage(
                            "Grand Armada Repelled: High-command prototype weapons and Heavy Assault Mech LPCs recovered from flagship wreckage.",
                            Misc.getPositiveHighlightColor()
                    );
                }
                break;
            case 2:
                cargo.getCredits().add(100000f);
                cargo.addWeapons("magellan_quenchgun", 2);
                cargo.addWeapons("magellan_bonecracker", 1);
                cargo.addFighters("magellan_corvette_blackcollar_wing", 1);
                cargo.addCommodity(com.fs.starfarer.api.impl.campaign.ids.Commodities.SUPPLIES, 120f);
                if (Global.getSector() != null && Global.getSector().getCampaignUI() != null) {
                    Global.getSector().getCampaignUI().addMessage(
                            "Blackcollar Task Force Repelled: Special forces ordnance and Blackcollar Corvette LPC recovered.",
                            Misc.getHighlightColor()
                    );
                }
                break;
            case 1:
            default:
                cargo.getCredits().add(50000f);
                cargo.addWeapons("magellan_medgatling", 2);
                cargo.addFighters("magellan_corvette_startiger_wing", 1);
                cargo.addCommodity(com.fs.starfarer.api.impl.campaign.ids.Commodities.SUPPLIES, 60f);
                if (Global.getSector() != null && Global.getSector().getCampaignUI() != null) {
                    Global.getSector().getCampaignUI().addMessage(
                            "Pursuit Squadron Repelled: Combat salvage and Skytiger Gunship LPC recovered.",
                            Misc.getHighlightColor()
                    );
                }
                break;
        }
    }

    public static float getThreat() {
        if (Global.getSector() == null || Global.getSector().getMemoryWithoutUpdate() == null) return 0f;
        return Global.getSector().getMemoryWithoutUpdate().getFloat(KEY);
    }

    public static void setThreat(float threat) {
        if (Global.getSector() == null || Global.getSector().getMemoryWithoutUpdate() == null) return;
        Global.getSector().getMemoryWithoutUpdate().set(KEY, Math.max(0f, threat));
        Global.getSector().getMemoryWithoutUpdate().set("$magellan_necksnapper_discovered", true);
    }

    public static void addThreat(float amount) {
        setThreat(getThreat() + amount);
    }

    public static boolean isUnderCooldown() {
        if (Global.getSector() == null || Global.getSector().getMemoryWithoutUpdate() == null) return false;
        return Global.getSector().getMemoryWithoutUpdate().contains(COOLDOWN_KEY);
    }
}
