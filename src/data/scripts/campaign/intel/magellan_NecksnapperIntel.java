package data.scripts.campaign.intel;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.comm.IntelInfoPlugin;
import com.fs.starfarer.api.campaign.comm.IntelInfoPlugin.ArrowData;
import com.fs.starfarer.api.impl.campaign.fleets.RouteLocationCalculator;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.intel.events.BaseEventIntel;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.BaseTooltipCreator;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.SectorMapAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI.TooltipCreator;
import com.fs.starfarer.api.util.Misc;
import data.campaign.fleets.magellan_NecksnapperManager;
import data.campaign.ids.magellan_Factions;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Major Event Intel tracker for the Magellan Necksnapper Protocol escalation framework.
 * Uses Starsector's native BaseEventIntel graphical progress bar and stage markers
 * while keeping sector memory as the single source of truth for threat progression.
 */
public class magellan_NecksnapperIntel extends BaseEventIntel {

    public static final String INTEL_KEY = "$magellan_NecksnapperIntel";
    public static final int MAX_THREAT = 350;

    public enum Stage {
        INACTIVE,
        WARNING,
        CRISIS,
        CLIMAX
    }

    public static magellan_NecksnapperIntel get() {
        if (Global.getSector() == null) return null;
        if (Global.getSector().getMemoryWithoutUpdate() != null) {
            Object cached = Global.getSector().getMemoryWithoutUpdate().get(INTEL_KEY);
            if (cached instanceof magellan_NecksnapperIntel) {
                return (magellan_NecksnapperIntel) cached;
            }
        }
        if (Global.getSector().getIntelManager() != null) {
            IntelInfoPlugin found = Global.getSector().getIntelManager().getFirstIntel(magellan_NecksnapperIntel.class);
            if (found instanceof magellan_NecksnapperIntel) {
                if (Global.getSector().getMemoryWithoutUpdate() != null) {
                    Global.getSector().getMemoryWithoutUpdate().set(INTEL_KEY, found);
                }
                return (magellan_NecksnapperIntel) found;
            }
        }
        return null;
    }

    public static void ensureExists() {
        if (get() == null && Global.getSector() != null && Global.getSector().getIntelManager() != null) {
            magellan_NecksnapperIntel intel = new magellan_NecksnapperIntel();
            if (Global.getSector().getMemoryWithoutUpdate() != null) {
                Global.getSector().getMemoryWithoutUpdate().set(INTEL_KEY, intel);
            }
            Global.getSector().getIntelManager().addIntel(intel, true);
        }
    }

    public magellan_NecksnapperIntel() {
        super();
        setupStages();
        syncProgressFromMemory();
        if (Global.getSector() != null && Global.getSector().getMemoryWithoutUpdate() != null) {
            Global.getSector().getMemoryWithoutUpdate().set(INTEL_KEY, this);
        }
    }

    protected void setupStages() {
        this.maxProgress = MAX_THREAT;
        if (this.stages == null) {
            this.stages = new ArrayList<>();
        } else {
            this.stages.clear();
        }

        addStage(Stage.INACTIVE, 0, StageIconSize.SMALL);
        EventStageData inactive = getDataFor(Stage.INACTIVE);
        if (inactive != null) {
            inactive.showIconIfFirstStage = false;
            inactive.sendIntelUpdateOnReaching = false;
        }

        addStage(Stage.WARNING, 100, StageIconSize.SMALL);
        EventStageData warning = getDataFor(Stage.WARNING);
        if (warning != null) {
            warning.sendIntelUpdateOnReaching = false;
        }

        addStage(Stage.CRISIS, 200, StageIconSize.MEDIUM);
        EventStageData crisis = getDataFor(Stage.CRISIS);
        if (crisis != null) {
            crisis.sendIntelUpdateOnReaching = false;
        }

        addStage(Stage.CLIMAX, 300, StageIconSize.LARGE);
        EventStageData climax = getDataFor(Stage.CLIMAX);
        if (climax != null) {
            climax.sendIntelUpdateOnReaching = false;
        }
    }

    /**
     * Ensures BaseEventIntel superclass fields, stage definitions, progress sync,
     * and script/listener registrations are intact (critical for pre-upgrade saves).
     */
    public void ensureInitializedAndRegistered() {
        if (this.stages == null) {
            this.stages = new ArrayList<>();
        }
        if (this.factors == null) {
            this.factors = new ArrayList<>();
        }
        if (this.random == null) {
            this.random = new Random();
        }
        if (this.sortTier == null) {
            this.sortTier = IntelSortTier.TIER_2;
        }
        if (this.maxProgress != MAX_THREAT || this.stages.isEmpty()
                || getDataFor(Stage.INACTIVE) == null
                || getDataFor(Stage.WARNING) == null
                || getDataFor(Stage.CRISIS) == null
                || getDataFor(Stage.CLIMAX) == null) {
            setupStages();
        }
        syncProgressFromMemory();
        if (Global.getSector() != null) {
            if (!Global.getSector().hasScript(getClass())) {
                Global.getSector().addScript(this);
            }
            if (Global.getSector().getListenerManager() != null
                    && !Global.getSector().getListenerManager().hasListener(this)) {
                Global.getSector().getListenerManager().addListener(this);
            }
        }
    }

    protected Object readResolve() {
        ensureInitializedAndRegistered();
        return this;
    }

    /**
     * Synchronizes BaseEventIntel.progress directly from sector memory without emitting
     * duplicate stage-reached notifications (magellan_NecksnapperManager is the single source of truth).
     */
    public void syncProgressFromMemory() {
        if (Global.getSector() == null || Global.getSector().getMemoryWithoutUpdate() == null) {
            return;
        }
        if (isInCooldown()) {
            this.progress = 0;
        } else {
            this.progress = Math.max(0, Math.min(MAX_THREAT, Math.round(getCurrentThreat())));
        }
    }

    public static float getCurrentThreat() {
        if (Global.getSector() == null || Global.getSector().getMemoryWithoutUpdate() == null) return 0f;
        return Global.getSector().getMemoryWithoutUpdate().getFloat(magellan_NecksnapperManager.KEY);
    }

    public static boolean isInCooldown() {
        if (Global.getSector() == null || Global.getSector().getMemoryWithoutUpdate() == null) return false;
        return Global.getSector().getMemoryWithoutUpdate().contains(magellan_NecksnapperManager.COOLDOWN_KEY);
    }

    public static Stage getCurrentStage() {
        if (isInCooldown()) return Stage.INACTIVE;
        float threat = getCurrentThreat();
        if (threat >= 300) return Stage.CLIMAX;
        if (threat >= 200) return Stage.CRISIS;
        if (threat >= 100) return Stage.WARNING;
        return Stage.INACTIVE;
    }

    public static String getStageTitle(Stage stage, boolean inCooldown) {
        if (inCooldown) return "Truce / Rebuilding (Ceasefire Active)";
        switch (stage) {
            case CLIMAX:
                return "Stage 3: Climax (Grand Armada Mobilized)";
            case CRISIS:
                return "Stage 2: Crisis (Assault Task Force)";
            case WARNING:
                return "Stage 1: Warning (Skytiger Interceptors)";
            case INACTIVE:
            default:
                return "Stage 0: Reconnaissance (Calm / Passive)";
        }
    }

    public static Color getStageColor(Stage stage, boolean inCooldown) {
        if (inCooldown) return Misc.getPositiveHighlightColor();
        switch (stage) {
            case CLIMAX:
                return Color.RED;
            case CRISIS:
                return Color.YELLOW;
            case WARNING:
                return Color.GREEN;
            case INACTIVE:
            default:
                return Misc.getGrayColor();
        }
    }

    public static String getProgressBar(int current, int max, int totalBars) {
        int filled = (int) Math.round(((double) Math.max(0, current) / Math.max(1, max)) * totalBars);
        filled = Math.max(0, Math.min(totalBars, filled));
        StringBuilder sb = new StringBuilder();
        sb.append("[ ");
        for (int i = 0; i < totalBars; i++) {
            if (i < filled) sb.append("|");
            else sb.append("-");
        }
        sb.append(" ] ");
        int pct = (int) Math.round(((double) Math.max(0, current) / Math.max(1, max)) * 100.0);
        pct = Math.max(0, Math.min(100, pct));
        sb.append(pct).append("%");
        return sb.toString();
    }

    private static String getFactionCrest(String factionId, String fallbackPath) {
        if (Global.getSector() != null && Global.getSector().getFaction(factionId) != null) {
            String crest = Global.getSector().getFaction(factionId).getCrest();
            if (crest != null && !crest.isEmpty()) {
                return crest;
            }
        }
        return fallbackPath;
    }

    @Override
    protected void advanceImpl(float amount) {
        syncProgressFromMemory();
        super.advanceImpl(amount);
    }

    @Override
    public void reportEconomyTick(int iterIndex) {
        // Sync only: magellan_NecksnapperManager is the single source of truth for threat progression.
        syncProgressFromMemory();
    }

    @Override
    public int getProgress() {
        syncProgressFromMemory();
        return super.getProgress();
    }

    @Override
    public float getProgressFraction() {
        syncProgressFromMemory();
        return super.getProgressFraction();
    }

    @Override
    public boolean isEventProgressANegativeThingForThePlayer() {
        return true;
    }

    @Override
    public boolean withMonthlyFactors() {
        return false;
    }

    @Override
    public boolean withOneTimeFactors() {
        return false;
    }

    @Override
    public String getName() {
        return "Magellan Escalation Level";
    }

    @Override
    public String getIcon() {
        return getFactionCrest(magellan_Factions.MG_PROTECTORATE, "graphics/Magellan/factions/crest_protectorate.png");
    }

    @Override
    public FactionAPI getFactionForUIColors() {
        if (Global.getSector() != null) {
            FactionAPI protectorate = Global.getSector().getFaction(magellan_Factions.MG_PROTECTORATE);
            if (protectorate != null) {
                return protectorate;
            }
        }
        return super.getFactionForUIColors();
    }

    @Override
    public Color getBarColor() {
        if (isInCooldown()) {
            return Misc.interpolateColor(Misc.getPositiveHighlightColor(), Color.black, 0.25f);
        }
        return Misc.interpolateColor(new Color(220, 65, 45, 255), Color.black, 0.2f);
    }

    @Override
    public Color getBarBracketColor() {
        if (isInCooldown()) {
            return Misc.getPositiveHighlightColor();
        }
        return new Color(235, 95, 65, 255);
    }

    @Override
    protected Color getBaseStageColor(Object stageId) {
        if (isInCooldown()) {
            return Misc.getPositiveHighlightColor();
        }
        if (stageId == Stage.CLIMAX) {
            return Misc.getNegativeHighlightColor();
        }
        if (stageId == Stage.CRISIS) {
            return Misc.getHighlightColor();
        }
        if (stageId == Stage.WARNING) {
            return new Color(230, 155, 55, 255);
        }
        return Misc.getGrayColor();
    }

    @Override
    protected String getStageIconImpl(Object stageId) {
        if (stageId == Stage.WARNING) {
            return getFactionCrest(magellan_Factions.MG_SKYTIGER, "graphics/Magellan/factions/crest_skytigers.png");
        }
        if (stageId == Stage.CRISIS) {
            return getFactionCrest(magellan_Factions.MG_BLACKCOLLAR, "graphics/Magellan/factions/crest_blackcollar.png");
        }
        if (stageId == Stage.CLIMAX) {
            return getFactionCrest(magellan_Factions.MG_PROTECTORATE, "graphics/Magellan/factions/crest_protectorate.png");
        }
        if (isInCooldown() && Global.getSettings() != null) {
            String respite = Global.getSettings().getSpriteName("events", "piracy_respite");
            if (respite != null && !respite.isEmpty()) {
                return respite;
            }
        }
        return getIcon();
    }

    @Override
    public TooltipCreator getBarTooltip() {
        return new BaseTooltipCreator() {
            @Override
            public float getTooltipWidth(Object tooltipParam) {
                return 450f;
            }

            @Override
            public void createTooltip(TooltipMakerAPI tooltip, boolean expanded, Object tooltipParam) {
                syncProgressFromMemory();
                float opad = 10f;
                Color hl = Misc.getHighlightColor();
                boolean inCooldown = isInCooldown();
                Stage stage = getCurrentStage();
                String stageTitle = getStageTitle(stage, inCooldown);
                Color stageColor = getStageColor(stage, inCooldown);

                if (inCooldown) {
                    float daysLeft = Global.getSector() != null && Global.getSector().getMemoryWithoutUpdate() != null
                            ? Global.getSector().getMemoryWithoutUpdate().getFloat(magellan_NecksnapperManager.COOLDOWN_KEY) : 0f;
                    tooltip.addPara("Post-Climax Ceasefire active: ~%s days remaining.", 0f,
                            Misc.getPositiveHighlightColor(), String.format("%.0f", daysLeft));
                } else {
                    int threat = (int) getCurrentThreat();
                    tooltip.addPara("Escalation threat: %s out of %s points.", 0f, hl,
                            "" + threat, "" + MAX_THREAT);
                }

                tooltip.addPara("Current posture: %s.", opad, Misc.getTextColor(), stageColor, stageTitle);
                tooltip.addPara(
                        "Attacking Protectorate convoys, patrols, or sub-faction fleets increases escalation threat. When no hunter fleet is active, threat decays by ~0.5 points per day.",
                        opad);
            }
        };
    }

    @Override
    public TooltipCreator getStageTooltipImpl(final Object stageId) {
        final EventStageData esd = getDataFor(stageId);
        if (esd == null) return null;

        return new BaseTooltipCreator() {
            @Override
            public float getTooltipWidth(Object tooltipParam) {
                return 420f;
            }

            @Override
            public void createTooltip(TooltipMakerAPI tooltip, boolean expanded, Object tooltipParam) {
                float opad = 10f;
                Color hl = Misc.getHighlightColor();

                if (stageId == Stage.WARNING) {
                    tooltip.addTitle("Stage 1: Warning (Skytiger Interceptors)", new Color(230, 155, 55, 255));
                    tooltip.addPara("Threshold: %s - %s Threat Points.", opad, hl, "100", "199");
                    tooltip.addPara(
                            "High-speed Skytiger aerospace pursuit squadrons are dispatched from Annore to hunt down commerce raiders.",
                            opad);
                } else if (stageId == Stage.CRISIS) {
                    tooltip.addTitle("Stage 2: Crisis (Blackcollar Assault Task Force)", Misc.getHighlightColor());
                    tooltip.addPara("Threshold: %s - %s Threat Points.", opad, hl, "200", "299");
                    tooltip.addPara(
                            "Blackcollar heavy kinetic assault task forces with Skytiger escorts mobilize to crush persistent hostile operations.",
                            opad);
                } else if (stageId == Stage.CLIMAX) {
                    tooltip.addTitle("Stage 3: Climax (Admiralty Grand Armada)", Misc.getNegativeHighlightColor());
                    tooltip.addPara("Threshold: %s - %s Threat Points.", opad, hl, "300", "" + MAX_THREAT);
                    tooltip.addPara(
                            "The Admiralty Grand Retribution Armada mobilizes from Jeshad with Blackcollar and Skytiger battle groups. Repelling it enforces a 180-day ceasefire.",
                            opad);
                } else {
                    tooltip.addTitle("Stage 0: Reconnaissance / Ceasefire", Misc.getGrayColor());
                    tooltip.addPara("Threshold: %s - %s Threat Points.", opad, hl, "0", "99");
                    tooltip.addPara(
                            "Local Protectorate patrols operate normally with no dedicated Necksnapper hunter battlegroup deployed.",
                            opad);
                }
            }
        };
    }

    @Override
    public void addStageDescriptionText(TooltipMakerAPI info, float width, Object stageId) {
        syncProgressFromMemory();
        Stage activeStage = getCurrentStage();
        if (stageId != activeStage) {
            return;
        }

        float opad = 10f;
        float spad = 3f;
        Color tc = Misc.getTextColor();
        Color hl = Misc.getHighlightColor();
        boolean inCooldown = isInCooldown();
        float threat = getCurrentThreat();
        String stageTitle = getStageTitle(activeStage, inCooldown);
        Color stageColor = getStageColor(activeStage, inCooldown);

        if (inCooldown) {
            float daysLeft = Global.getSector() != null && Global.getSector().getMemoryWithoutUpdate() != null
                    ? Global.getSector().getMemoryWithoutUpdate().getFloat(magellan_NecksnapperManager.COOLDOWN_KEY) : 0f;
            LabelAPI statusLabel = info.addPara("Current Posture: %s (~%s days remaining)",
                    0f, tc, stageColor, stageTitle, String.format("%.0f", daysLeft));
            if (statusLabel != null) {
                statusLabel.setHighlight(stageTitle, String.format("%.0f", daysLeft));
                statusLabel.setHighlightColors(stageColor, hl);
            }
        } else {
            LabelAPI statusLabel = info.addPara("Current Posture: %s (%s / %s Threat)",
                    0f, tc, stageColor, stageTitle, "" + (int) threat, "" + MAX_THREAT);
            if (statusLabel != null) {
                statusLabel.setHighlight(stageTitle, "" + (int) threat, "" + MAX_THREAT);
                statusLabel.setHighlightColors(stageColor, hl, hl);
            }
        }

        info.addPara(
                "The Necksnapper Protocol is the Magellan Protectorate's high-readiness retaliation and suppression framework. As hostile forces inflict damage on Protectorate shipping and naval patrols, Admiralty command escalates dedicated pacification battlegroups.",
                spad);

        String synopsis;
        if (inCooldown) {
            synopsis = "The destruction of the Grand Armada has severely crippled Protectorate naval command. A temporary ceasefire is in effect while command hierarchies regroup.";
        } else {
            switch (activeStage) {
                case CLIMAX:
                    synopsis = "Tier-1 Existential Threat declaration active. The Admiralty Grand Armada has mobilized for sector-wide interdiction.";
                    break;
                case CRISIS:
                    synopsis = "Blackcollar heavy kinetic assault task forces are deployed to crush insurgent or pirate resistance with overwhelming firepower.";
                    break;
                case WARNING:
                    synopsis = "Skytiger high-speed interceptor detachments are deployed on aggressive pursuit vectors across regional trade lanes.";
                    break;
                case INACTIVE:
                default:
                    synopsis = "The Admiralty currently categorizes your fleet as a minor nuisance or routine civilian presence. Local patrols operate normally.";
                    break;
            }
        }
        info.addPara(synopsis, stageColor, opad);
    }

    @Override
    public void afterStageDescriptions(TooltipMakerAPI info) {
        syncProgressFromMemory();
        float opad = 10f;
        float spad = 3f;
        Color tc = Misc.getTextColor();
        Color hl = Misc.getHighlightColor();
        Color pos = Misc.getPositiveHighlightColor();
        Color neg = Misc.getNegativeHighlightColor();

        float threat = getCurrentThreat();
        boolean inCooldown = isInCooldown();

        TooltipMakerAPI sub = info.beginSubTooltip(getBarWidth());
        TooltipMakerAPI target = (sub != null) ? sub : info;

        // Tactical Situation & Hunter Operations
        target.addSectionHeading("Tactical Situation & Fleet Telemetry", Alignment.MID, opad);

        if (inCooldown) {
            float daysLeft = Global.getSector() != null && Global.getSector().getMemoryWithoutUpdate() != null
                    ? Global.getSector().getMemoryWithoutUpdate().getFloat(magellan_NecksnapperManager.COOLDOWN_KEY) : 0f;
            LabelAPI cdLabel = target.addPara("Post-Climax Ceasefire: Protectorate task forces stand down for approximately %s more days.",
                    opad, tc, pos, String.format("%.0f", daysLeft));
            if (cdLabel != null) {
                cdLabel.setHighlight(String.format("%.0f", daysLeft));
                cdLabel.setHighlightColors(hl);
            }
        } else {
            CampaignFleetAPI hunter = null;
            CampaignFleetAPI player = null;
            if (Global.getSector() != null) {
                player = Global.getSector().getPlayerFleet();
                if (Global.getSector().getMemoryWithoutUpdate() != null) {
                    hunter = (CampaignFleetAPI) Global.getSector().getMemoryWithoutUpdate().get(magellan_NecksnapperManager.HUNTER_FLEET_KEY);
                }
            }

            if (hunter != null && hunter.isAlive()) {
                String hunterLoc = hunter.getContainingLocation() != null ? hunter.getContainingLocation().getName() : "Hyperspace";
                target.addPara("Active Pacification Fleet: %s in %s (Fleet Points: %s)", opad, tc, neg,
                        hunter.getName(), hunterLoc, "" + hunter.getFleetPoints());

                float distLY = (player != null && hunter.getLocationInHyperspace() != null && player.getLocationInHyperspace() != null)
                        ? Misc.getDistanceLY(hunter.getLocationInHyperspace(), player.getLocationInHyperspace()) : 0f;
                float etaDays = 0f;
                if (player != null) {
                    try {
                        etaDays = RouteLocationCalculator.getTravelDays(hunter, player);
                    } catch (Throwable t) {
                        etaDays = 0f;
                    }
                }
                boolean inSame = player != null && hunter.getContainingLocation() != null && hunter.getContainingLocation() == player.getContainingLocation();

                String contactState = "IN TRANSIT";
                Color stateColor = hl;
                if (inSame && hunter.getLocation() != null && player.getLocation() != null) {
                    float distUnits = Misc.getDistance(hunter.getLocation(), player.getLocation());
                    if (distUnits < 1000f) {
                        contactState = "ENGAGING";
                        stateColor = neg;
                    } else {
                        contactState = "IN SYSTEM";
                        stateColor = neg;
                    }
                }

                LabelAPI trackLabel = target.addPara("Intercept Telemetry: Contact State: %s | Distance: %s LY | Estimated Transit: ~%s days",
                        spad, tc, stateColor, contactState, String.format("%.1f", distLY), String.format("%.0f", etaDays));
                if (trackLabel != null) {
                    trackLabel.setHighlight(contactState, String.format("%.1f", distLY), String.format("%.0f", etaDays));
                    trackLabel.setHighlightColors(stateColor, hl, hl);
                }
            } else if (threat >= 100) {
                target.addPara("Mobilization Notice: Threat level is elevated. A dedicated response fleet is currently staging in Magellan core space.", opad, tc, hl);
            } else {
                target.addPara("Operational Calm: Threat level is stable. No specialized hunter battlegroups are tracking your fleet.", opad, tc, pos);
            }

            bullet(target);
            target.addPara("Threat Accumulation: Attacking Protectorate trade convoys, raiding commercial ports, or engaging patrol flotillas increases escalation points.", spad);
            target.addPara("Retaliation Dynamics: Defeating an active response fleet immediately advances the protocol toward higher-tier battlegroups.", spad);
            target.addPara("Passive Threat Decay: When no hunter fleet is engaged in an active chase, threat decays at ~0.5 points per day.", spad);
            unindent(target);
        }

        // Escalation Tier Reference
        target.addSectionHeading("Escalation Tier Directory", Alignment.MID, opad);
        bullet(target);
        target.addPara("Stage 0: Reconnaissance (0 - 99 Points) - Routine customs patrols, no dedicated interception forces.", spad);
        target.addPara("Stage 1: Warning (100 - 199 Points) - High-speed Skytiger aerospace detachments deployed to harry commerce raiders.", spad);
        target.addPara("Stage 2: Crisis (200 - 299 Points) - Heavy Blackcollar assault battlegroups deployed with heavy armor and kinetic artillery.", spad);
        target.addPara("Stage 3: Climax (300 - 350 Points) - Admiralty Grand Armada dispatched to deliver decisive, crushing suppression.", spad);
        unindent(target);

        if (sub != null) {
            info.endSubTooltip();
            if (sub.getPosition() != null) {
                sub.getPosition().setHeight(sub.getHeightSoFar());
            }
            info.addCustom(sub, opad);
        }
    }

    @Override
    public void createLargeDescription(CustomPanelAPI panel, float width, float height) {
        ensureInitializedAndRegistered();
        super.createLargeDescription(panel, width, height);
    }

    @Override
    public boolean isHidden() {
        if (Global.getSector() == null || Global.getSector().getMemoryWithoutUpdate() == null) {
            return true;
        }
        if (Global.getSector().getMemoryWithoutUpdate().getBoolean("$magellan_necksnapper_discovered")) {
            return false;
        }
        return getCurrentThreat() <= 0f && !isInCooldown();
    }

    @Override
    public IntelSortTier getSortTier() {
        return IntelSortTier.TIER_2;
    }

    @Override
    public void createIntelInfo(TooltipMakerAPI info, ListInfoMode mode) {
        syncProgressFromMemory();
        super.createIntelInfo(info, mode);
    }

    @Override
    protected void addBulletPoints(TooltipMakerAPI info, ListInfoMode mode, boolean isUpdate, Color tc, float pad) {
        float threat = getCurrentThreat();
        boolean inCooldown = isInCooldown();
        Stage stage = getCurrentStage();
        String stageName = getStageTitle(stage, inCooldown);
        Color stageColor = getStageColor(stage, inCooldown);

        // Bullet 1: Alert Level & Threat points
        LabelAPI b1 = info.addPara("Alert Level: %s (%s/%s Threat)", pad, tc, stageColor, stageName, "" + (int) threat, "" + MAX_THREAT);
        if (b1 != null) {
            b1.setHighlight(stageName, "" + (int) threat, "" + MAX_THREAT);
            b1.setHighlightColors(stageColor, Misc.getHighlightColor(), Misc.getHighlightColor());
        }

        // Bullet 2: Fleet / Truce Status
        CampaignFleetAPI hunter = null;
        CampaignFleetAPI player = null;
        if (Global.getSector() != null) {
            player = Global.getSector().getPlayerFleet();
            if (Global.getSector().getMemoryWithoutUpdate() != null) {
                hunter = (CampaignFleetAPI) Global.getSector().getMemoryWithoutUpdate().get(magellan_NecksnapperManager.HUNTER_FLEET_KEY);
            }
        }

        if (inCooldown) {
            float daysLeft = Global.getSector().getMemoryWithoutUpdate().getFloat(magellan_NecksnapperManager.COOLDOWN_KEY);
            LabelAPI b2 = info.addPara("Status: Ceasefire active (~%s days remaining)", pad, tc, Misc.getPositiveHighlightColor(), String.format("%.0f", daysLeft));
            if (b2 != null) {
                b2.setHighlight("Ceasefire active", String.format("%.0f", daysLeft));
                b2.setHighlightColors(Misc.getPositiveHighlightColor(), Misc.getHighlightColor());
            }
        } else if (hunter != null && hunter.isAlive()) {
            String hunterLoc = hunter.getContainingLocation() != null ? hunter.getContainingLocation().getName() : "Hyperspace";
            float distLY = (player != null && hunter.getLocationInHyperspace() != null && player.getLocationInHyperspace() != null)
                    ? Misc.getDistanceLY(hunter.getLocationInHyperspace(), player.getLocationInHyperspace()) : 0f;
            boolean inSame = player != null && hunter.getContainingLocation() != null && hunter.getContainingLocation() == player.getContainingLocation();

            String locDesc = inSame ? "In System" : String.format("%.1f LY away", distLY);
            LabelAPI b2 = info.addPara("Pacification Fleet: %s in %s (%s)", pad, tc, Misc.getNegativeHighlightColor(), hunter.getName(), hunterLoc, locDesc);
            if (b2 != null) {
                b2.setHighlight(hunter.getName(), locDesc);
                b2.setHighlightColors(Misc.getNegativeHighlightColor(), inSame ? Misc.getNegativeHighlightColor() : Misc.getHighlightColor());
            }
        } else {
            LabelAPI b2 = info.addPara("Active Patrols: Routine monitoring (No dedicated hunter fleet deployed)", pad, tc, Misc.getGrayColor());
            if (b2 != null) {
                b2.setHighlight("Routine monitoring");
                b2.setHighlightColors(Misc.getPositiveHighlightColor());
            }
        }
    }

    @Override
    public List<ArrowData> getArrowData(SectorMapAPI map) {
        List<ArrowData> arrows = new ArrayList<>();
        if (Global.getSector() == null || Global.getSector().getMemoryWithoutUpdate() == null) return arrows;
        CampaignFleetAPI hunter = (CampaignFleetAPI) Global.getSector().getMemoryWithoutUpdate().get(magellan_NecksnapperManager.HUNTER_FLEET_KEY);
        CampaignFleetAPI player = Global.getSector().getPlayerFleet();
        if (hunter != null && hunter.isAlive() && player != null
                && hunter.getContainingLocation() != null && player.getContainingLocation() != null) {
            ArrowData arrow = new ArrowData(hunter, player);
            arrow.color = new Color(240, 70, 50, 200);
            arrow.width = 15f;
            arrow.alphaMult = 0.85f;
            arrows.add(arrow);
        }
        return arrows;
    }

    @Override
    public SectorEntityToken getMapLocation(SectorMapAPI map) {
        if (Global.getSector() == null) return null;
        if (Global.getSector().getMemoryWithoutUpdate() != null) {
            CampaignFleetAPI hunter = (CampaignFleetAPI) Global.getSector().getMemoryWithoutUpdate().get(magellan_NecksnapperManager.HUNTER_FLEET_KEY);
            if (hunter != null && hunter.isAlive()) return hunter;
        }
        StarSystemAPI khamn = Global.getSector().getStarSystem("Khamn");
        if (khamn == null) khamn = Global.getSector().getStarSystem("khamn");
        return khamn != null ? khamn.getCenter() : null;
    }

    @Override
    public Set<String> getIntelTags(SectorMapAPI map) {
        Set<String> tags = super.getIntelTags(map);
        tags.add(Tags.INTEL_MILITARY);
        tags.add(Tags.INTEL_HOSTILITIES);
        tags.add("Magellan");
        tags.add(magellan_Factions.MG_PROTECTORATE);
        return tags;
    }
}
