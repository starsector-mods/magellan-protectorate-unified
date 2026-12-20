package data.scripts.campaign.intel;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.comm.IntelInfoPlugin.ArrowData;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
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
import data.campaign.econ.magellan_LevellerCellCondition;
import data.campaign.fleets.magellan_LevellerInsurgencyManager;
import data.campaign.ids.magellan_Factions;
import data.hullmods.magellan_hullmodUtils;

import java.awt.Color;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Major Event Intel tracker for the sector-wide Leveller Dynamic Insurgents system.
 * Uses Starsector's native BaseEventIntel graphical progress bar and stage marker system
 * while keeping sector memory as the single source of truth for logistics progression.
 */
public class magellan_LevellerInsurgencyIntel extends BaseEventIntel {

    public static final String INTEL_KEY = "$magellan_LevellerInsurgencyIntel";
    public static final String MEMORY_KEY_LOGISTICS_SCORE = "magellan_leveller_logistics_score";
    public static final String INTEL_TAG_INSURGENCY = "Insurgency";
    public static final int MAX_LOGISTICS = 300;

    public enum Stage {
        AGITATION,
        INSURGENCY,
        REVOLUTION
    }

    public static class LevellerOperation {
        private String name;
        private SectorEntityToken origin;
        private SectorEntityToken target;
        private MarketAPI targetMarket;
        private float intensity;
        private String status;

        public LevellerOperation(String name, SectorEntityToken origin, SectorEntityToken target, MarketAPI targetMarket, float intensity, String status) {
            this.name = name;
            this.origin = origin;
            this.target = target;
            this.targetMarket = targetMarket;
            this.intensity = intensity;
            this.status = status;
        }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public SectorEntityToken getOrigin() { return origin; }
        public void setOrigin(SectorEntityToken origin) { this.origin = origin; }
        public SectorEntityToken getTarget() { return target; }
        public void setTarget(SectorEntityToken target) { this.target = target; }
        public MarketAPI getTargetMarket() { return targetMarket; }
        public void setTargetMarket(MarketAPI targetMarket) { this.targetMarket = targetMarket; }
        public float getIntensity() { return intensity; }
        public void setIntensity(float intensity) { this.intensity = intensity; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
    }

    protected float logisticsRating = 0.0f;
    protected List<SectorEntityToken> sortieLocations = new ArrayList<>();
    protected List<MarketAPI> targetMarkets = new ArrayList<>();
    protected List<LevellerOperation> operations = new ArrayList<>();

    public magellan_LevellerInsurgencyIntel() {
        super();
        setupStages();
        syncProgressFromMemory();
        if (Global.getSector() != null && Global.getSector().getMemoryWithoutUpdate() != null) {
            Global.getSector().getMemoryWithoutUpdate().set(INTEL_KEY, this);
        }
    }

    protected void setupStages() {
        this.maxProgress = MAX_LOGISTICS;
        if (this.stages == null) {
            this.stages = new ArrayList<>();
        } else {
            this.stages.clear();
        }

        addStage(Stage.AGITATION, 0, StageIconSize.SMALL);
        EventStageData agitation = getDataFor(Stage.AGITATION);
        if (agitation != null) {
            agitation.showIconIfFirstStage = false;
            agitation.sendIntelUpdateOnReaching = false;
        }

        addStage(Stage.INSURGENCY, 100, StageIconSize.MEDIUM);
        EventStageData insurgency = getDataFor(Stage.INSURGENCY);
        if (insurgency != null) {
            insurgency.sendIntelUpdateOnReaching = false;
        }

        addStage(Stage.REVOLUTION, 200, StageIconSize.LARGE);
        EventStageData revolution = getDataFor(Stage.REVOLUTION);
        if (revolution != null) {
            revolution.sendIntelUpdateOnReaching = false;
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
        if (this.sortieLocations == null) {
            this.sortieLocations = new ArrayList<>();
        }
        if (this.targetMarkets == null) {
            this.targetMarkets = new ArrayList<>();
        }
        if (this.operations == null) {
            this.operations = new ArrayList<>();
        }
        if (this.maxProgress != MAX_LOGISTICS || this.stages.isEmpty()
                || getDataFor(Stage.AGITATION) == null
                || getDataFor(Stage.INSURGENCY) == null
                || getDataFor(Stage.REVOLUTION) == null) {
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
     * duplicate stage-reached notifications (LevellerInsurgencyManager is the single source of truth).
     */
    public void syncProgressFromMemory() {
        if (Global.getSector() == null || Global.getSector().getMemoryWithoutUpdate() == null) {
            return;
        }
        int clamped = Math.max(0, Math.min(MAX_LOGISTICS, getLogisticsScore()));
        this.progress = clamped;
        this.logisticsRating = clamped / (float) MAX_LOGISTICS;
    }

    private static float computeLogisticsRatingFromScore() {
        return Math.max(0f, Math.min(1.0f, getLogisticsScore() / (float) MAX_LOGISTICS));
    }

    public static Stage getStageForScore(int score) {
        if (score >= 200) return Stage.REVOLUTION;
        if (score >= 100) return Stage.INSURGENCY;
        return Stage.AGITATION;
    }

    public static magellan_LevellerInsurgencyIntel get() {
        if (Global.getSector() == null || Global.getSector().getIntelManager() == null) {
            return null;
        }
        return (magellan_LevellerInsurgencyIntel) Global.getSector().getIntelManager().getFirstIntel(magellan_LevellerInsurgencyIntel.class);
    }

    public static void ensureExists() {
        if (get() == null && Global.getSector() != null && Global.getSector().getIntelManager() != null) {
            magellan_LevellerInsurgencyIntel intel = new magellan_LevellerInsurgencyIntel();
            Global.getSector().getIntelManager().addIntel(intel, true);
        }
    }

    public static magellan_LevellerInsurgencyIntel getInstance() {
        return get();
    }

    public static magellan_LevellerInsurgencyIntel getOrCreate() {
        magellan_LevellerInsurgencyIntel intel = get();
        if (intel == null && Global.getSector() != null && Global.getSector().getIntelManager() != null) {
            intel = new magellan_LevellerInsurgencyIntel();
            Global.getSector().getIntelManager().addIntel(intel);
        }
        return intel;
    }

    public static magellan_LevellerInsurgencyIntel addOrUpdate() {
        return getOrCreate();
    }

    public static int getLogisticsScore() {
        if (Global.getSector() == null || Global.getSector().getMemoryWithoutUpdate() == null) {
            return 0;
        }
        Object val = Global.getSector().getMemoryWithoutUpdate().get("$" + MEMORY_KEY_LOGISTICS_SCORE);
        if (val == null) {
            val = Global.getSector().getMemoryWithoutUpdate().get(MEMORY_KEY_LOGISTICS_SCORE);
        }
        if (val instanceof Number) {
            return ((Number) val).intValue();
        }
        return 0;
    }

    public static void setLogisticsScore(int score) {
        if (Global.getSector() == null || Global.getSector().getMemoryWithoutUpdate() == null) {
            return;
        }
        int clamped = Math.max(0, Math.min(MAX_LOGISTICS, score));
        Global.getSector().getMemoryWithoutUpdate().set("$" + MEMORY_KEY_LOGISTICS_SCORE, clamped);
    }

    public static void addLogisticsScore(int amount) {
        setLogisticsScore(getLogisticsScore() + amount);
    }

    public static String getReadinessTier(int score) {
        if (score < 100) {
            return "Stage 1: Underground Agitation";
        } else if (score < 200) {
            return "Stage 2: Coordinated Insurgency";
        } else {
            return "Stage 3: Sector-Wide Revolution";
        }
    }

    public static Color getReadinessColor(int score) {
        if (score >= 200) return Color.RED;
        if (score >= 100) return Color.YELLOW;
        return magellan_hullmodUtils.getLevellerHLColor();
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

    @Override
    protected void advanceImpl(float amount) {
        syncProgressFromMemory();
        super.advanceImpl(amount);
    }

    @Override
    public void reportEconomyTick(int iterIndex) {
        // Sync only: magellan_LevellerInsurgencyManager is the single source of truth for logistics progression.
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
    public boolean withMonthlyFactors() {
        return false;
    }

    @Override
    public boolean withOneTimeFactors() {
        return false;
    }

    @Override
    public String getName() {
        return "Leveller Insurgency Network";
    }

    @Override
    public String getSmallDescriptionTitle() {
        return getName();
    }

    @Override
    public String getIcon() {
        if (Global.getSector() != null && Global.getSector().getFaction(magellan_Factions.MG_LEVELLERS) != null) {
            return Global.getSector().getFaction(magellan_Factions.MG_LEVELLERS).getCrest();
        }
        return "graphics/Magellan/factions/crest_levellers.png";
    }

    @Override
    public FactionAPI getFactionForUIColors() {
        if (Global.getSector() != null) {
            FactionAPI levellers = Global.getSector().getFaction(magellan_Factions.MG_LEVELLERS);
            if (levellers != null) {
                return levellers;
            }
        }
        return super.getFactionForUIColors();
    }

    @Override
    public Color getBarColor() {
        Color base = magellan_hullmodUtils.getLevellerHLColor();
        return Misc.interpolateColor(base, Color.black, 0.25f);
    }

    @Override
    public Color getBarBracketColor() {
        return magellan_hullmodUtils.getLevellerHLColor();
    }

    @Override
    protected Color getBaseStageColor(Object stageId) {
        if (stageId == Stage.REVOLUTION) {
            return Misc.getNegativeHighlightColor();
        }
        if (stageId == Stage.INSURGENCY) {
            return Misc.getHighlightColor();
        }
        return magellan_hullmodUtils.getLevellerHLColor();
    }

    @Override
    protected String getStageIconImpl(Object stageId) {
        if (stageId == Stage.AGITATION) {
            if (Global.getSettings() != null) {
                String sprite = Global.getSettings().getSpriteName("intel", "sleeper_cells");
                if (sprite != null && !sprite.isEmpty()) return sprite;
            }
            return getIcon();
        }
        if (stageId == Stage.INSURGENCY) {
            if (Global.getSettings() != null) {
                String sprite = Global.getSettings().getSpriteName("intel", "active_cells");
                if (sprite != null && !sprite.isEmpty()) return sprite;
            }
            return getIcon();
        }
        if (stageId == Stage.REVOLUTION) {
            return getIcon();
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
                int score = getProgress();
                String tier = getReadinessTier(score);
                Color tierColor = getReadinessColor(score);
                Color hl = Misc.getHighlightColor();

                tooltip.addPara("Insurgency logistics: %s out of %s points.", 0f, hl,
                        "" + score, "" + MAX_LOGISTICS);
                tooltip.addPara("Current operational tier: %s (%s operational readiness).", opad,
                        Misc.getTextColor(), tierColor, tier, String.format("%.0f%%", getLogisticsRating() * 100f));
                tooltip.addPara(
                        "Logistics grows as Leveller partisans smuggle arms, raid Protectorate shipping, or receive deliveries at Rosebriar Station, and decays by ~1 point per day when no active sorties are deployed.",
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
                Color lev = magellan_hullmodUtils.getLevellerHLColor();

                if (stageId == Stage.AGITATION) {
                    tooltip.addTitle("Stage 1: Underground Agitation", lev);
                    tooltip.addPara("Threshold: %s - %s Logistics Points.", opad, hl, "0", "99");
                    tooltip.addPara(
                            "Clandestine sleeper cells infiltrate vulnerable worlds across Protectorate space, probing defenses and establishing covert supply conduits.",
                            opad);
                } else if (stageId == Stage.INSURGENCY) {
                    tooltip.addTitle("Stage 2: Coordinated Insurgency", Misc.getHighlightColor());
                    tooltip.addPara("Threshold: %s - %s Logistics Points.", opad, hl, "100", "199");
                    tooltip.addPara(
                            "Partisan squadrons escalate to organized blockade runners, commerce raiders, and sustained logistical resupply of infiltrated colonies.",
                            opad);
                } else if (stageId == Stage.REVOLUTION) {
                    tooltip.addTitle("Stage 3: Sector-Wide Revolution", Misc.getNegativeHighlightColor());
                    tooltip.addPara("Threshold: %s - %s Logistics Points.", opad, hl, "200", "" + MAX_LOGISTICS);
                    tooltip.addPara(
                            "Rosebriar Station deploys full-strength revolutionary strike wings and multi-pronged insurrection sorties across Protectorate core worlds.",
                            opad);
                }
            }
        };
    }

    @Override
    public void addStageDescriptionText(TooltipMakerAPI info, float width, Object stageId) {
        syncProgressFromMemory();
        int score = getProgress();
        Stage activeStage = getStageForScore(score);
        if (stageId != activeStage) {
            return;
        }

        float opad = 10f;
        float spad = 3f;
        Color tc = Misc.getTextColor();
        Color hl = Misc.getHighlightColor();
        Color pos = Misc.getPositiveHighlightColor();
        String tier = getReadinessTier(score);
        Color tierColor = getReadinessColor(score);
        String ratingPct = String.format("%.0f%%", getLogisticsRating() * 100f);

        LabelAPI header = info.addPara("Operational Readiness: %s (%s / %s Logistics | %s Efficiency)",
                0f, tc, tierColor, tier, "" + score, "" + MAX_LOGISTICS, ratingPct);
        if (header != null) {
            header.setHighlight(tier, "" + score, "" + MAX_LOGISTICS, ratingPct);
            header.setHighlightColors(tierColor, hl, hl, pos);
        }

        info.addPara(
                "The Leveller Movement is a radical egalitarian revolutionary network waging an asymmetric guerrilla war against the autocratic rule of the Magellan Protectorate from Rosebriar Station in the Rose Nebula.",
                spad);

        if (activeStage == Stage.REVOLUTION) {
            info.addPara(
                    "Revolutionary supply reserves are fully mobilized. Heavy partisan task forces and strike wings are operating at peak sortie tempo.",
                    tierColor, opad);
        } else if (activeStage == Stage.INSURGENCY) {
            info.addPara(
                    "Coordinated insurgency is underway. Armed blockade runners and raiding detachments are actively reinforcing sleeper cells across the sector.",
                    tierColor, opad);
        } else {
            info.addPara(
                    "Underground agitation persists across Protectorate frontiers. Covert cells are gathering materiel and probing garrison coverage.",
                    tierColor, opad);
        }
    }

    @Override
    public void afterStageDescriptions(TooltipMakerAPI info) {
        syncProgressFromMemory();
        float opad = 10f;
        float spad = 3f;
        Color tc = Misc.getTextColor();
        Color hl = Misc.getHighlightColor();
        Color pos = Misc.getPositiveHighlightColor();
        Color lev = magellan_hullmodUtils.getLevellerHLColor();
        Color mag = magellan_hullmodUtils.getMagellanHLColor();

        TooltipMakerAPI sub = info.beginSubTooltip(getBarWidth());
        TooltipMakerAPI target = (sub != null) ? sub : info;

        // Subverted Colonies & Cell Activity
        target.addSectionHeading("Infiltrated Colonies & Sleeper Cells", Alignment.MID, opad);

        List<MarketAPI> targets = getActiveTargetColonies();
        if (targets.isEmpty()) {
            target.addPara("No active target colonies are currently under insurgent cell subversion.", Misc.getGrayColor(), opad);
        } else {
            target.addPara("Colonies actively harboring clandestine Leveller partisan cells:", opad);
            bullet(target);
            for (MarketAPI m : targets) {
                if (m == null) continue;
                String factionName = m.getFaction() != null ? m.getFaction().getDisplayName() : "Unknown";
                LabelAPI row = target.addPara("%s (%s, Size %s)", spad, tc, hl, m.getName(), factionName, String.valueOf(m.getSize()));
                if (row != null) {
                    row.setHighlight(m.getName(), factionName);
                    row.setHighlightColors(hl, m.getFaction() != null ? m.getFaction().getBaseUIColor() : hl);
                }
            }
            unindent(target);
        }

        // Active Partisan Sorties & Field Operations
        target.addSectionHeading("Active Partisan Sorties & Telemetry", Alignment.MID, opad);

        magellan_LevellerInsurgencyManager manager = magellan_LevellerInsurgencyManager.getInstance();
        List<CampaignFleetAPI> activeFleets = (manager != null) ? manager.getActiveFleets() : null;

        if (activeFleets == null || activeFleets.isEmpty()) {
            target.addPara("No partisan task forces or blockade runners are currently in transit.", Misc.getGrayColor(), opad);
        } else {
            bullet(target);
            for (CampaignFleetAPI fleet : activeFleets) {
                if (fleet == null || !fleet.isAlive() || fleet.getMemoryWithoutUpdate() == null) continue;

                String fleetName = fleet.getName() != null ? fleet.getName() : "Unknown Fleet";
                String locationName = fleet.getContainingLocation() != null
                        ? fleet.getContainingLocation().getName() : "Hyperspace";

                String sortieTypeRaw = fleet.getMemoryWithoutUpdate().getString(magellan_LevellerInsurgencyManager.FLAG_SORTIE_TYPE);
                String sortieType = sortieTypeRaw != null ? sortieTypeRaw.replace("_", " ") : "Sortie";

                String marketId = fleet.getMemoryWithoutUpdate().getString(magellan_LevellerInsurgencyManager.FLAG_TARGET_MARKET);
                MarketAPI targetMarket = (marketId != null && Global.getSector() != null && Global.getSector().getEconomy() != null)
                        ? Global.getSector().getEconomy().getMarket(marketId) : null;
                String targetName = targetMarket != null ? targetMarket.getName() : "Core Space";

                String distStr = "N/A";
                String etaStr = "N/A";
                if (targetMarket != null && targetMarket.getPrimaryEntity() != null
                        && fleet.getLocationInHyperspace() != null
                        && targetMarket.getPrimaryEntity().getLocationInHyperspace() != null) {
                    float distLY = Misc.getDistanceLY(
                            fleet.getLocationInHyperspace(),
                            targetMarket.getPrimaryEntity().getLocationInHyperspace()
                    );
                    distStr = String.format("%.1f", distLY);
                    SectorEntityToken targetEntity = targetMarket.getPrimaryEntity();
                    try {
                        float etaDays = RouteLocationCalculator.getTravelDays(fleet, targetEntity);
                        if (!Float.isNaN(etaDays) && !Float.isInfinite(etaDays) && etaDays >= 0) {
                            etaStr = String.format("%.0f", etaDays);
                        }
                    } catch (Throwable t) {
                        etaStr = "N/A";
                    }
                }

                LabelAPI fleetRow = target.addPara("%s (%s) | Target: %s | Mission: %s | Distance: %s LY (ETA: ~%s days)",
                        spad, tc, lev, fleetName, locationName, targetName, sortieType, distStr, etaStr);
                if (fleetRow != null) {
                    fleetRow.setHighlight(fleetName, targetName, sortieType, distStr, etaStr);
                    fleetRow.setHighlightColors(lev, hl, pos, hl, hl);
                }
            }
            unindent(target);
        }

        target.addPara("Network Attrition: Logistics score passively decreases by ~1 point per day when no active sorties are deployed.", pos, opad);

        // Dual-Path Strategic Guidance
        target.addSectionHeading("Dual-Path Strategic Guidance", Alignment.MID, opad);

        target.addPara("Path I: Allied Revolutionary Support (Pro-Leveller)", lev, opad);
        bullet(target);
        target.addPara("Smuggle Hand Weapons and Supplies to colonies infiltrated by Leveller cells to reinforce underground partisans.", spad);
        target.addPara("Deliver Heavy Machinery and Munitions to Rosebriar Station in the Rose Nebula to replenish sortie logistics.", spad);
        target.addPara("Escort Leveller commerce raiders, blockade runners, and strike wings operating in Protectorate systems.", spad);
        unindent(target);

        target.addPara("Path II: Protectorate Counter-Insurgency (Pro-Protectorate)", mag, opad);
        bullet(target);
        target.addPara("Construct Military Bases or High Commands on vulnerable colonies to suppress cell activity.", spad);
        target.addPara("Maintain colony stability at 8 or higher to starve out insurgent agitators and eradicate sleeper cells within 15 days.", spad);
        target.addPara("Intercept and destroy Leveller arms smugglers and raiding fleets before they reach target colonies.", spad);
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
        return false;
    }

    @Override
    public IntelSortTier getSortTier() {
        return IntelSortTier.TIER_2;
    }

    @Override
    public String getCommMessageSound() {
        return getSoundMajorPosting();
    }

    public SectorEntityToken getRosebriarStation() {
        if (Global.getSector() == null) return null;
        SectorEntityToken station = Global.getSector().getEntityById(magellan_LevellerInsurgencyManager.ROSEBRIAR_STATION_ID);
        if (station != null) return station;
        magellan_LevellerInsurgencyManager manager = magellan_LevellerInsurgencyManager.getInstance();
        if (manager != null) {
            return manager.getRosebriarStation();
        }
        return null;
    }

    public List<MarketAPI> getActiveTargetColonies() {
        Set<MarketAPI> colonies = new LinkedHashSet<>(targetMarkets);

        if (Global.getSector() != null && Global.getSector().getEconomy() != null) {
            List<MarketAPI> allMarkets = Global.getSector().getEconomy().getMarketsCopy();
            if (allMarkets != null) {
                for (MarketAPI market : allMarkets) {
                    if (market != null && !market.isHidden() && (market.hasCondition(magellan_LevellerCellCondition.CONDITION_ID)
                            || market.hasCondition("magellan_leveller_cell"))) {
                        colonies.add(market);
                    }
                }
            }
        }

        magellan_LevellerInsurgencyManager manager = magellan_LevellerInsurgencyManager.getInstance();
        if (manager != null) {
            List<CampaignFleetAPI> fleets = manager.getActiveFleets();
            if (fleets != null) {
                for (CampaignFleetAPI fleet : fleets) {
                    if (fleet == null || fleet.getMemoryWithoutUpdate() == null) continue;
                    String marketId = fleet.getMemoryWithoutUpdate().getString(magellan_LevellerInsurgencyManager.FLAG_TARGET_MARKET);
                    if (marketId != null && Global.getSector() != null && Global.getSector().getEconomy() != null) {
                        MarketAPI market = Global.getSector().getEconomy().getMarket(marketId);
                        if (market != null) {
                            colonies.add(market);
                        }
                    }
                }
            }
        }

        return new ArrayList<>(colonies);
    }

    public List<SectorEntityToken> getActiveSortieLocations() {
        Set<SectorEntityToken> locations = new LinkedHashSet<>(sortieLocations);

        magellan_LevellerInsurgencyManager manager = magellan_LevellerInsurgencyManager.getInstance();
        if (manager != null) {
            List<CampaignFleetAPI> fleets = manager.getActiveFleets();
            if (fleets != null) {
                for (CampaignFleetAPI fleet : fleets) {
                    if (fleet != null && fleet.isAlive()) {
                        locations.add(fleet);
                    }
                }
            }
        }

        return new ArrayList<>(locations);
    }

    @Override
    public SectorEntityToken getMapLocation(SectorMapAPI map) {
        List<SectorEntityToken> locations = getActiveSortieLocations();
        if (!locations.isEmpty() && locations.get(0) != null) {
            return locations.get(0);
        }
        for (MarketAPI targetMarket : getActiveTargetColonies()) {
            if (targetMarket != null && targetMarket.getPrimaryEntity() != null) {
                return targetMarket.getPrimaryEntity();
            }
        }
        SectorEntityToken rosebriar = getRosebriarStation();
        if (rosebriar != null) return rosebriar;
        return null;
    }

    @Override
    public List<ArrowData> getArrowData(SectorMapAPI map) {
        List<ArrowData> arrows = new ArrayList<>();
        SectorEntityToken rosebriar = getRosebriarStation();

        for (LevellerOperation op : operations) {
            if (op == null) continue;
            SectorEntityToken origin = op.getOrigin() != null ? op.getOrigin() : rosebriar;
            SectorEntityToken target = op.getTarget();
            if (target == null && op.getTargetMarket() != null) {
                target = op.getTargetMarket().getPrimaryEntity();
            }
            if (origin != null && target != null && origin != target
                    && origin.getContainingLocation() != null && target.getContainingLocation() != null) {
                ArrowData arrow = new ArrowData(origin, target);
                arrow.color = magellan_hullmodUtils.getLevellerHLColor();
                arrow.width = 15f;
                arrow.alphaMult = 0.85f;
                arrows.add(arrow);
            }
        }

        magellan_LevellerInsurgencyManager manager = magellan_LevellerInsurgencyManager.getInstance();
        if (manager != null) {
            List<CampaignFleetAPI> fleets = manager.getActiveFleets();
            if (fleets != null) {
                for (CampaignFleetAPI fleet : fleets) {
                    if (fleet == null || !fleet.isAlive() || fleet.getMemoryWithoutUpdate() == null || fleet.getContainingLocation() == null) continue;
                    String marketId = fleet.getMemoryWithoutUpdate().getString(magellan_LevellerInsurgencyManager.FLAG_TARGET_MARKET);
                    if (marketId == null) continue;
                    MarketAPI targetMarket = Global.getSector() != null && Global.getSector().getEconomy() != null
                            ? Global.getSector().getEconomy().getMarket(marketId) : null;
                    if (targetMarket == null || targetMarket.getPrimaryEntity() == null) continue;
                    SectorEntityToken targetEntity = targetMarket.getPrimaryEntity();
                    if (targetEntity == fleet || targetEntity.getContainingLocation() == null) continue;
                    ArrowData arrow = new ArrowData(fleet, targetEntity);
                    arrow.color = magellan_hullmodUtils.getLevellerHLColor();
                    arrow.width = 12f;
                    arrow.alphaMult = 0.75f;
                    arrows.add(arrow);
                }
            }
        }

        if (arrows.isEmpty() && rosebriar != null && rosebriar.getContainingLocation() != null) {
            for (MarketAPI market : getActiveTargetColonies()) {
                if (market != null && market.getPrimaryEntity() != null && market.getPrimaryEntity() != rosebriar
                        && market.getPrimaryEntity().getContainingLocation() != null) {
                    ArrowData arrow = new ArrowData(rosebriar, market.getPrimaryEntity());
                    arrow.color = magellan_hullmodUtils.getLevellerHLColor();
                    arrow.width = 12f;
                    arrow.alphaMult = 0.75f;
                    arrows.add(arrow);
                }
            }
        }

        return arrows;
    }

    @Override
    public Set<String> getIntelTags(SectorMapAPI map) {
        Set<String> tags = super.getIntelTags(map);
        tags.add(Tags.INTEL_MILITARY);
        tags.add(Tags.INTEL_HOSTILITIES);
        tags.add("Magellan");
        tags.add(magellan_Factions.MG_LEVELLERS);
        tags.add(magellan_Factions.MG_PROTECTORATE);
        return tags;
    }

    @Override
    public void createIntelInfo(TooltipMakerAPI info, ListInfoMode mode) {
        syncProgressFromMemory();
        super.createIntelInfo(info, mode);
    }

    @Override
    protected void addBulletPoints(TooltipMakerAPI info, ListInfoMode mode, boolean isUpdate, Color tc, float pad) {
        int score = getLogisticsScore();
        String tier = getReadinessTier(score);
        Color tierColor = getReadinessColor(score);

        // Bullet 1: Status & Readiness
        LabelAPI b1 = info.addPara("Alert Level: %s (%s/%s Logistics)", pad, tc, tierColor, tier, "" + score, "" + MAX_LOGISTICS);
        if (b1 != null) {
            b1.setHighlight(tier, "" + score, "" + MAX_LOGISTICS);
            b1.setHighlightColors(tierColor, Misc.getHighlightColor(), Misc.getHighlightColor());
        }

        // Bullet 2: Infiltrated target colonies and field sorties
        List<MarketAPI> colonies = getActiveTargetColonies();
        List<SectorEntityToken> sorties = getActiveSortieLocations();
        String targetDesc = colonies.isEmpty() ? "No colonies subverted" : colonies.size() + " subverted colonies";
        String sortieDesc = sorties.size() + " active sorties";

        LabelAPI b2 = info.addPara("Network Presence: %s | %s", pad, tc, Misc.getHighlightColor(), targetDesc, sortieDesc);
        if (b2 != null) {
            b2.setHighlight(targetDesc, sortieDesc);
            b2.setHighlightColors(colonies.isEmpty() ? Misc.getGrayColor() : Misc.getHighlightColor(), Misc.getHighlightColor());
        }
    }

    @Override
    public boolean shouldRemoveIntel() {
        return false;
    }

    // Operations, Sorties, and Target Management
    public float getLogisticsRating() {
        if (Global.getSector() != null && Global.getSector().getMemoryWithoutUpdate() != null) {
            return computeLogisticsRatingFromScore();
        }
        return Math.max(0f, Math.min(1.0f, logisticsRating));
    }

    public void setLogisticsRating(float logisticsRating) {
        this.logisticsRating = Math.max(0f, Math.min(1.0f, logisticsRating));
        if (Global.getSector() != null && Global.getSector().getMemoryWithoutUpdate() != null) {
            setLogisticsScore(Math.round(this.logisticsRating * MAX_LOGISTICS));
            syncProgressFromMemory();
        }
    }

    public List<MarketAPI> getTargetMarkets() {
        return targetMarkets;
    }

    public void addTargetMarket(MarketAPI market) {
        if (market != null && !targetMarkets.contains(market)) {
            targetMarkets.add(market);
        }
    }

    public void removeTargetMarket(MarketAPI market) {
        targetMarkets.remove(market);
    }

    public List<SectorEntityToken> getSortieLocations() {
        return sortieLocations;
    }

    public void addSortieLocation(SectorEntityToken location) {
        if (location != null && !sortieLocations.contains(location)) {
            sortieLocations.add(location);
        }
    }

    public void removeSortieLocation(SectorEntityToken location) {
        sortieLocations.remove(location);
    }

    public List<LevellerOperation> getOperations() {
        return operations;
    }

    public void addOperation(LevellerOperation operation) {
        if (operation != null && !operations.contains(operation)) {
            operations.add(operation);
        }
    }

    public void removeOperation(LevellerOperation operation) {
        operations.remove(operation);
    }
}
